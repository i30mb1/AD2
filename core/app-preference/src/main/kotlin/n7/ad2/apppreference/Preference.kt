package n7.ad2.apppreference

interface Preference {
    suspend fun isNeedToUpdateNews(): Boolean
    suspend fun saveUpdateNewsDate()
    suspend fun isNeedToUpdateSettings(): Boolean
    suspend fun saveSettings(data: String)
    suspend fun getSettings(): String
    suspend fun isLogWidgetEnabled(): Boolean
}
