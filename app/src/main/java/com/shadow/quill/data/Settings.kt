package com.shadow.quill.data

import android.content.Context
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Prefs(
    val defaultColor: NoteColor = NoteColor.WHITE,
    val sinkChecked: Boolean = true,
    val trashDays: Int = 30,
    val grid: Boolean = true,
    val sort: SortOrder = SortOrder.EDITED,
    val askedNotifications: Boolean = false,
)

class SettingsStore(context: Context) {
    private val sp = context.getSharedPreferences("quill_settings", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(read())
    val flow: StateFlow<Prefs> = _flow
    val value: Prefs get() = _flow.value

    private fun read() = Prefs(
        NoteColor.from(sp.getString("color", null)), sp.getBoolean("sink", true), sp.getInt("trashDays", 30),
        sp.getBoolean("grid", true), SortOrder.from(sp.getString("sort", null)), sp.getBoolean("askedNotif", false),
    )

    fun update(f: (Prefs) -> Prefs) {
        val n = f(_flow.value)
        sp.edit().putString("color", n.defaultColor.name).putBoolean("sink", n.sinkChecked).putInt("trashDays", n.trashDays)
            .putBoolean("grid", n.grid).putString("sort", n.sort.name).putBoolean("askedNotif", n.askedNotifications).apply()
        _flow.value = n
    }

    fun reset() { sp.edit().clear().commit(); _flow.value = read() }
}
