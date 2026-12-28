@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.ios

import kotlin.math.roundToInt
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import n7.ad2.core.ui.performance.ResourceUsage
import n7.ad2.core.ui.performance.UsageInfoMapper
import n7.ad2.sections.api.DeviceUsage
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSSelectorFromString
import platform.QuartzCore.CADisplayLink
import platform.darwin.CPU_STATE_IDLE
import platform.darwin.CPU_STATE_MAX
import platform.darwin.HOST_CPU_LOAD_INFO
import platform.darwin.KERN_SUCCESS
import platform.darwin.NSObject
import platform.darwin.TASK_VM_INFO
import platform.darwin.host_cpu_load_info_data_t
import platform.darwin.host_statistics
import platform.darwin.integer_tVar
import platform.darwin.mach_host_self
import platform.darwin.mach_msg_type_number_tVar
import platform.darwin.mach_task_self_
import platform.darwin.task_info
import platform.darwin.task_vm_info_data_t

/** As often as on Android. */
private const val PERIOD_MS = 300L
private const val MEGABYTE = 1_048_576L

/** The tile of the menu: how busy the processor of the whole device is, how much memory the app takes and how smooth it moves. */
internal fun deviceUsage(): Flow<DeviceUsage> = flow {
    val mapper = UsageInfoMapper()
    val processor = Processor()
    val frames = Frames()
    try {
        while (true) {
            delay(PERIOD_MS)
            val (fps, highest, isJank) = frames.take()
            val resources = ResourceUsage(
                cpu = mapper.getCpu(processor.usage()),
                ram = mapper.getRam(used = memoryOfApp() / MEGABYTE, total = NSProcessInfo.processInfo.physicalMemory.toLong() / 2 / MEGABYTE),
                fps = mapper.getFps(fps, highest),
            )
            emit(DeviceUsage(resources, isJank))
        }
    } finally {
        frames.stop()
    }
}.flowOn(Dispatchers.Main)

/** The system counts the ticks from its start: two looks at them tell about the time between. */
private class Processor {

    private var before = ticks()
    private var last = 0

    fun usage(): Int {
        val now = ticks()
        val passed = now.zip(before) { new, old -> (new - old).toLong() }
        before = now
        val all = passed.sum()
        // the system does not count at every look
        if (all > 0) last = ((all - passed[CPU_STATE_IDLE]) * 100 / all).toInt()
        return last
    }

    private fun ticks(): List<UInt> = memScoped {
        val load = alloc<host_cpu_load_info_data_t>()
        val count = alloc<mach_msg_type_number_tVar>()
        count.value = (sizeOf<host_cpu_load_info_data_t>() / sizeOf<integer_tVar>()).convert()
        val isKnown = host_statistics(mach_host_self(), HOST_CPU_LOAD_INFO, load.ptr.reinterpret(), count.ptr) == KERN_SUCCESS
        List(CPU_STATE_MAX) { state -> if (isKnown) load.cpu_ticks[state] else 0u }
    }
}

/** The same number the system looks at when it decides which app to close. */
private fun memoryOfApp(): Long = memScoped {
    val info = alloc<task_vm_info_data_t>()
    val count = alloc<mach_msg_type_number_tVar>()
    count.value = (sizeOf<task_vm_info_data_t>() / sizeOf<integer_tVar>()).convert()
    if (task_info(mach_task_self_, TASK_VM_INFO.convert(), info.ptr.reinterpret(), count.ptr) == KERN_SUCCESS) info.phys_footprint.toLong() else 0
}

/** Only counts the frames and asks for none: the menu that does not move is not drawn. */
@OptIn(BetaInteropApi::class)
private class Frames : NSObject() {

    private var count = 0
    private var first = 0.0
    private var last = 0.0
    private var step = 1.0 / 60
    private var isLate = false
    private val link = CADisplayLink.displayLinkWithTarget(this, NSSelectorFromString("tick:")).also { it.addToRunLoop(NSRunLoop.mainRunLoop, NSRunLoopCommonModes) }

    @ObjCAction
    fun tick(link: CADisplayLink) {
        val now = link.timestamp
        val next = link.targetTimestamp - now
        if (count == 0) first = now else if (isLate(passed = now - last, before = step, next = next)) isLate = true
        step = next
        last = now
        count++
    }

    /** @return frames per second, how many there can be and whether one of them was late */
    fun take(): Triple<Int?, Int, Boolean> {
        val highest = (1 / step).roundToInt()
        val fps = if (count > 1) ((count - 1) / (last - first)).roundToInt() else null
        val taken = Triple(fps, highest, isLate)
        // the last frame is the first one of the next look
        first = last
        count = if (count > 0) 1 else 0
        isLate = false
        return taken
    }

    fun stop() = link.invalidate()
}

/** All in seconds: [passed] since the last frame, [before] and [next] are how long the frames before and after this one are to be. */
internal fun isLate(passed: Double, before: Double, next: Double): Boolean = passed > maxOf(before, next) * 1.5
