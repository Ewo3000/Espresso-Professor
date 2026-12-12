package com.espressoprofessor.app.data.local.entity

enum class RoastLevel(val labelDe: String) {
    LIGHT("Hell"),
    MEDIUM("Mittel"),
    DARK("Dunkel")
}

enum class BeanStatus(val labelDe: String) {
    ACTIVE_HOPPER("Im Hopper"),
    ARCHIVED("Archiv")
}

enum class BasketType(val labelDe: String) {
    SINGLE("Single"),
    DOUBLE("Double")
}

enum class ThemeMode(val labelDe: String) {
    DARK("Dunkel (OLED)"),
    SYSTEM("System"),
    LIGHT("Hell")
}
