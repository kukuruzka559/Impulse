package com.example.impulse.data.repository

import com.example.impulse.data.model.Contact

object ContactRepository {

    val contacts = mutableListOf(
        Contact(1, "Отец Артемий (пастор)", "В сети", "ОА"),
        Contact(2, "Матушка Анастасия", "В сети", "МА"),
        Contact(3, "КотоВедун (Андрей С.)", "В сети", "КВ"),
        Contact(4, "Светлана Молитвенница", "В сети", "СМ"),
        Contact(5, "Ди-джей Псалмопевец (Максим)", "В сети", "ДП"),
        Contact(6, "Сестра Вероника (флорист)", "В сети", "СВ"),
        Contact(7, "Батюшка-гитарист (о. Роман)", "В сети", "БГ"),
        Contact(8, "Дед Ефрем (сторож храма)", "Не в сети", "ДЕ"),
        Contact(9, "Алёна-воскресная школа", "В сети", "АВ")
    )
}