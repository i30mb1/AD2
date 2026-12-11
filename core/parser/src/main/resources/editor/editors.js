'use strict'
// Cards of the fields: state, buttons and an editor for every kind of text.

// ===== cards =====

const cards = {}

/** [style of the card, words of the tag, color of the tag] */
function cardState(path) {
  const field = S.fields[path]
  if (!field) {
    if (S.hero.accepted?.fields[path]) return ['edited', 'Сброшено', 'info']
    return ['', isEmpty(editable(path).source) ? 'Пусто' : editable(path).game ? 'Из игры' : 'Из вики', '']
  }
  if (isEmpty(field.value) && isEmpty(editable(path).source)) return ['', 'Пусто', '']
  if (field.stale) return ['stale', 'Патч изменил текст, перепроверьте', 'warn']
  if (!same(field.value, acceptedOf(path))) return ['edited', 'Изменено', 'info']
  return ['checked', '✓ Проверено', 'good']
}

function renderCard(path) {
  const [kind, , part] = path.split('/')
  const [title, hint] = kind === 'talent' ? [part === 'left' ? 'Слева' : 'Справа', null] : FIELDS[kind === 'ability' ? part : kind]
  cards[path] = h('section.card', { 'aria-label': fieldName(path) }, h('header', {}, h('h3', {}, title)), hint && h('p.hint', {}, hint), h('div.body'))
  fillCard(path)
  return cards[path]
}

function fillCard(path) {
  const body = cards[path].querySelector('.body')
  body.replaceChildren(...[
    S.fields[path]?.stale && h('div.reference', {}, h('b.cap', {}, 'Сейчас в игре'), rich(textOf(editable(path).source))),
    EDITORS[editable(path).kind](path),
    S.references.has(path) && reference(path),
  ].filter(Boolean))
  refreshCard(path)
  fitAll(body)
}

/** Only the header: the text stays untouched while a person types in it. */
function refreshCard(path) {
  const card = cards[path]
  if (!card) return
  const [style, label, tag] = cardState(path)
  const field = S.fields[path]
  card.className = 'card ' + style
  const header = card.querySelector('header')
  const isShown = S.references.has(path)
  const language = S.hero.lang === 'ru' ? ['английский', 'EN'] : ['русский', 'RU']
  // two cards of talents share one row, words do not fit there
  const isNarrow = path.startsWith('talent/')
  header.replaceChildren(...[
    header.querySelector('h3'),
    h('span.tag' + (tag && '.' + tag), {}, label),
    h('span.grow'),
    h('button.small.ghost', { 'aria-pressed': String(isShown), title: `${isShown ? 'Скрыть' : 'Показать'} ${language[0]}`, onclick: () => toggleReference(path) }, isNarrow ? language[1] : `${isShown ? 'Скрыть' : 'Показать'} ${language[0]}`),
    field && h('button.small.ghost', { title: editable(path).game ? 'Вернуть текст из игры' : 'Вернуть текст из вики', onclick: () => resetField(path) }, 'Сбросить'),
    (field?.stale || (!field && !isEmpty(valueOf(path)))) && h('button.small', { title: 'Текст правильный, менять нечего', onclick: () => approve(path) }, field?.stale ? 'Всё ещё верно' : 'Верно'),
  ].filter(Boolean))
}

function resetField(path) {
  delete S.fields[path]
  touched(path)
  fillCard(path)
  renderNotices()
}

function approve(path) {
  S.fields[path] = { value: clone(valueOf(path)), stale: false, confirmed: true }
  touched(path)
  fillCard(path)
  renderNotices()
}

/** One button after the last field, so that nobody clicks forty times. */
function renderApproveAll(tab) {
  const paths = S.hero.editable.map((field) => field.path).filter((path) => tabOf(path) === tab)
  const unchecked = () => paths.filter((path) => !S.fields[path] && !isEmpty(valueOf(path)))
  return h('button.add', {
    onclick: () => {
      const left = unchecked()
      left.forEach(approve)
      toast(left.length ? `Отмечено: ${left.length}` : 'Здесь уже всё отмечено')
    },
  }, 'Вся вкладка прочитана, остальное верно')
}

function setValue(path, value) {
  // headings that wait for their first entry stay on the page
  const hasDrafts = isEmpty(value) && Array.isArray(value) && value.length > 0
  if (same(value, editable(path).source) && !hasDrafts) delete S.fields[path]
  else S.fields[path] = { value, stale: false, confirmed: true }
  touched(path)
}

async function toggleReference(path) {
  if (S.references.has(path)) S.references.delete(path)
  else {
    try {
      S.other ||= await api('GET', heroPath(S.hero.folder, S.hero.lang === 'ru' ? 'en' : 'ru'))
    } catch (error) {
      return toast(error.message)
    }
    S.references.add(path)
  }
  fillCard(path)
}

function reference(path) {
  const value = S.other.fields[path]?.value ?? S.other.editable.find((field) => field.path === path)?.source
  const canCopy = !isEmpty(value) && isEmpty(valueOf(path))
  return h('div', {},
    h('div.reference', {}, h('b.cap', {}, S.hero.lang === 'ru' ? 'На английском' : 'На русском'), isEmpty(value) ? 'Там тоже пусто' : rich(textOf(value))),
    canCopy && h('div.buttons', {}, h('button.small', { onclick: () => { setValue(path, translateTitles(path, clone(value))); fillCard(path) } }, 'Скопировать сюда и перевести')))
}

/** Usual headings are translated at once, a person translates the rest. */
function translateTitles(path, value) {
  const [from, to] = S.hero.lang === 'ru' ? [PRESETS.en, PRESETS.ru] : [PRESETS.ru, PRESETS.en]
  if (!from[path]) return value
  const titles = new Map([...from[path].map(([title], index) => [title, to[path][index][0]]), ...from.parts.map((title, index) => [title, to.parts[index]])])
  return value.map((section) => ({ ...section, title: titles.get(section.title) || section.title }))
}

// ===== text areas =====

/** Browsers without field-sizing get the height from the text. */
const canFit = CSS.supports('field-sizing', 'content')
function fit(area) {
  if (canFit) return
  area.style.height = 'auto'
  area.style.height = area.scrollHeight + 2 + 'px'
}
const fitAll = (root) => canFit || requestAnimationFrame(() => root.querySelectorAll('textarea').forEach(fit))

/** Ctrl+B makes the selection bold. */
function area(value, label, onInput, placeholder) {
  return h('textarea', {
    'aria-label': label,
    placeholder: placeholder || '',
    value: value || '',
    rows: 2,
    lang: S.hero.lang,
    oninput: (event) => { fit(event.target); onInput(event.target.value) },
    onkeydown: (event) => {
      if (!(event.ctrlKey || event.metaKey) || event.code !== 'KeyB') return
      event.preventDefault()
      const { selectionStart: start, selectionEnd: end, value: text } = event.target
      event.target.setRangeText(`<b>${text.slice(start, end)}</b>`, start, end, 'end')
      onInput(event.target.value)
    },
  })
}

const iconButton = (text, label, onclick, disabled) => h('button.icon.ghost', { title: label, 'aria-label': label, onclick, disabled: !!disabled }, text)

// ===== editors by kind =====

const EDITORS = {
  text: (path) => area(valueOf(path), fieldName(path), (text) => setValue(path, text)),

  lines: (path) => area((valueOf(path) || []).join('\n'), fieldName(path), (text) => setValue(path, toLines(text)), 'Каждая строка — отдельный пункт'),

  playstyle: (path) => {
    const value = { text: '', pros: [], cons: [], ...clone(valueOf(path)) }
    const change = (part, next) => { value[part] = next; setValue(path, clone(value)) }
    return h('div', {},
      area(value.text, 'Стиль игры', (text) => change('text', text), 'Расскажите, как играть за героя…'),
      h('div.columns', {},
        h('div', {}, h('span.label.plus', {}, 'Плюсы, каждый с новой строки'), area(value.pros.join('\n'), 'Плюсы', (text) => change('pros', toLines(text)))),
        h('div', {}, h('span.label.minus', {}, 'Минусы, каждый с новой строки'), area(value.cons.join('\n'), 'Минусы', (text) => change('cons', toLines(text))))))
  },

  notes: (path) => {
    const notes = clone(valueOf(path)) || []
    const commit = () => setValue(path, clone(notes))
    const redraw = () => { commit(); fillCard(path) }
    return h('div', {},
      notes.map((note, index) => h('div.note', {},
        h('div', {}, note.tag && h('span.tag.info', {}, note.tag), area(note.text, 'Заметка', (text) => { note.text = text.replace(/\n/g, ' '); commit() })),
        h('div.tools', {},
          iconButton('↑', 'Выше', () => { swap(notes, index, index - 1); redraw() }, index === 0),
          iconButton('✕', 'Удалить', () => { notes.splice(index, 1); redraw() })))),
      h('button.add', { onclick: () => { notes.push({ text: '', tag: null, indent: 0 }); redraw(); focusLast(cards[path]) } }, '+ Заметка'))
  },

  sections: (path) => {
    const sections = clone(valueOf(path)) || []
    const presets = PRESETS[S.hero.lang][path]
    const commit = () => setValue(path, clone(sections))
    const redraw = () => { commit(); fillCard(path) }
    if (!sections.length) {
      const begin = () => { sections.push(...presets.map(([title, level]) => ({ title, level, entries: [] }))); redraw() }
      return h('button.add', { onclick: begin }, 'Пока пусто. Начать с готовых разделов: ' + presets.map(([title]) => title.toLowerCase()).join(', '))
    }
    const add = (title, level) => { sections.push({ title, level, entries: [] }); redraw() }
    return h('div', {},
      sections.map((section, index) => renderSection({ path, sections, section, index, commit, redraw })),
      h('div.buttons', {},
        presets.filter(([title]) => !sections.some((section) => section.title === title)).map(([title, level]) => h('button.small.ghost', { onclick: () => add(title, level) }, '+ ' + title)),
        h('button.small.ghost', { onclick: () => add('Новый раздел', presets[0][1]) }, '+ Свой раздел')))
  },
}

function renderSection({ path, sections, section, index, commit, redraw }) {
  const { entries } = section
  const hasIcons = path !== 'tips'
  const isPart = section.level > (path === 'counters' ? 2 : 3)
  // "Bad against" moves and goes away together with its parts
  const next = sections.findIndex((other, position) => position > index && other.level <= section.level)
  const size = (next < 0 ? sections.length : next) - index
  const before = sections.slice(0, index).findLastIndex((other) => other.level <= section.level)
  const isMovable = before >= 0 && sections[before].level === section.level
  const moveUp = () => { sections.splice(before, 0, ...sections.splice(index, size)); redraw() }
  const remove = () => { sections.splice(index, size); redraw() }
  const addEntry = (entry) => {
    entries.push({ name: null, icon: null, lines: [], ...entry })
    redraw()
    focusLast(cards[path].querySelectorAll('.section')[index])
  }
  const addPart = (title) => { sections.splice(index + size, 0, { title, level: 3, entries: [{ name: null, icon: null, lines: [] }] }); redraw() }
  const parts = path === 'counters' && !isPart ? PRESETS[S.hero.lang].parts.filter((title) => !sections.slice(index, index + size).some((part) => part.title === title)) : []
  return h('div.section' + (isPart ? '.part' : ''), {},
    h('div.row', {},
      h('input', { value: section.title, 'aria-label': 'Название раздела', oninput: (event) => { section.title = event.target.value; commit() } }),
      iconButton('↑', 'Раздел выше', moveUp, !isMovable),
      iconButton('✕', 'Удалить раздел', () => {
        if (sections.slice(index, index + size).some((part) => part.entries.length)) confirmDialog(`Удалить раздел «${section.title}»?`, 'Вместе со всем, что в нём написано.', 'Удалить', remove)
        else remove()
      })),
    entries.map((entry, position) => h('div.entry', {},
      entry.icon ? h('img', { src: picture(entry.icon), alt: '' }) : h('span.none', { 'aria-hidden': 'true' }, '•'),
      h('div', {},
        entry.name && h('div.name', {}, entry.name),
        area(entry.lines.join('\n'), entry.name || section.title, (text) => { entry.lines = toLines(text); commit() }, entry.name ? `Почему ${entry.name}?` : 'Каждая строка — отдельный совет')),
      h('div.tools', {},
        iconButton('↑', 'Выше', () => { swap(entries, position, position - 1); redraw() }, position === 0),
        iconButton('↓', 'Ниже', () => { swap(entries, position, position + 1); redraw() }, position === entries.length - 1),
        iconButton('✕', 'Удалить', () => { entries.splice(position, 1); redraw() })))),
    h('div.buttons', {},
      hasIcons && h('button.small', { onclick: () => pick(path === 'items' ? ['items'] : ['heroes', 'items'], (picked) => addEntry({ name: picked.name, icon: picked.icon })) }, path === 'items' ? '+ Предмет' : '+ Герой или предмет'),
      !entries.some((entry) => !entry.name) && h('button.small.ghost', { onclick: () => addEntry({}) }, '+ Совет'),
      parts.map((title) => h('button.small.ghost', { onclick: () => addPart(title) }, '+ ' + title))))
}

function swap(list, from, to) {
  [list[from], list[to]] = [list[to], list[from]]
}

const focusLast = (root) => [...root.querySelectorAll('textarea')].at(-1)?.focus()

// ===== before and after =====

function textOf(value) {
  if (isEmpty(value)) return ''
  if (typeof value === 'string') return value
  if (!Array.isArray(value)) {
    const part = (title, sign, lines) => lines?.length > 0 && `${title}:\n` + lines.map((line) => `${sign} ${line}`).join('\n')
    return [value.text, part('Плюсы', '+', value.pros), part('Минусы', '−', value.cons)].filter(Boolean).join('\n\n')
  }
  if (typeof value[0] === 'string') return value.map((line) => '• ' + line).join('\n')
  if ('entries' in value[0]) {
    return value.map((section) => [
      section.title.toUpperCase(),
      ...section.entries.flatMap((entry) => [entry.name && entry.name + ':', ...entry.lines.map((line) => '• ' + line)]),
    ].filter(Boolean).join('\n')).join('\n\n')
  }
  return value.map((note) => `• ${note.tag ? note.tag + ': ' : ''}${note.text}`).join('\n')
}

/** [kind, text] pieces: words that stayed, went away and came in, by the longest common subsequence. */
function diffWords(before, after) {
  let a = before.match(/\s+|\S+/g) || []
  let b = after.match(/\s+|\S+/g) || []
  const pieces = []
  const push = (kind, text) => {
    if (!text) return
    if (pieces.at(-1)?.[0] === kind) pieces.at(-1)[1] += text
    else pieces.push([kind, text])
  }
  let head = 0
  while (head < a.length && head < b.length && a[head] === b[head]) head++
  let tail = 0
  while (tail < a.length - head && tail < b.length - head && a.at(-1 - tail) === b.at(-1 - tail)) tail++
  push('same', a.slice(0, head).join(''))
  const rest = a.slice(a.length - tail).join('')
  a = a.slice(head, a.length - tail)
  b = b.slice(head, b.length - tail)
  if (a.length * b.length > 4e6) {
    push('del', a.join(''))
    push('ins', b.join(''))
  } else {
    const width = b.length + 1
    const common = new Uint16Array((a.length + 1) * width)
    for (let i = a.length - 1; i >= 0; i--) {
      for (let j = b.length - 1; j >= 0; j--) {
        common[i * width + j] = a[i] === b[j] ? common[(i + 1) * width + j + 1] + 1 : Math.max(common[(i + 1) * width + j], common[i * width + j + 1])
      }
    }
    let i = 0
    let j = 0
    while (i < a.length || j < b.length) {
      if (i < a.length && j < b.length && a[i] === b[j]) {
        push('same', a[i++])
        j++
      } else if (j >= b.length || (i < a.length && common[(i + 1) * width + j] >= common[i * width + j + 1])) push('del', a[i++])
      else push('ins', b[j++])
    }
  }
  push('same', rest)
  return pieces
}

function renderChanges() {
  const changed = changedPaths()
  const confirmed = confirmedPaths()
  if (!changed.length && !confirmed.length) return [h('p.nothing', {}, 'Изменений пока нет. Правьте тексты на других вкладках.')]
  return [
    ...changed.map((path) => h('section.card.edited', {},
      h('header', {}, h('h3', {}, fieldName(path)), h('span.grow'), h('button.small', { onclick: () => openTab(tabOf(path)) }, 'Править')),
      h('div.diff', {}, diffWords(textOf(acceptedOf(path)), textOf(valueOf(path))).map(([kind, text]) => (kind === 'same' ? text : h(kind, {}, text)))))),
    confirmed.length > 0 && h('section.card.checked', {}, h('header', {}, h('h3', {}, 'Проверено, без изменений')), h('p.hint', {}, confirmed.map(fieldName).join(', '))),
  ].filter(Boolean)
}
