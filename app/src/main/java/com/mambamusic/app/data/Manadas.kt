package com.mambamusic.app.data

/**
 * Las "manadas": cada género musical tiene su animal.
 * La búsqueda (query) es lo que se le pide a YouTube Music.
 */
data class Manada(
    val key: String,
    val animal: String,
    val emoji: String,
    val genre: String,
    val query: String,
    val color: Long,
)

object Manadas {
    val all = listOf(
        Manada("mamba", "Mamba", "🐍", "Reggaetón", "reggaeton hits", 0xFF3CEB7E),
        Manada("coqui", "Coquí", "🐸", "Salsa boricua", "salsa puerto rico clasicos", 0xFF8BE04E),
        Manada("tigre", "Tigre", "🐯", "Trap latino", "trap latino", 0xFFFF9F1C),
        Manada("leon", "León", "🦁", "Rock", "rock classics", 0xFFE8B84A),
        Manada("lobo", "Lobo", "🐺", "Metal", "metal hits", 0xFF9AA5B1),
        Manada("aguila", "Águila", "🦅", "Pop", "pop hits", 0xFFFF5D8F),
        Manada("gorila", "Gorila", "🦍", "Hip-hop", "hip hop hits", 0xFFB07CFF),
        Manada("pantera", "Pantera", "🐆", "R&B", "r&b hits", 0xFFE05A47),
        Manada("toro", "Toro", "🐂", "Regional mexicano", "regional mexicano exitos", 0xFFD9822B),
        Manada("flamenco", "Flamenco", "🦩", "Bachata", "bachata exitos", 0xFFFF7FB5),
        Manada("tiburon", "Tiburón", "🦈", "Electrónica", "electronic dance hits", 0xFF33C3F0),
        Manada("delfin", "Delfín", "🐬", "Chill", "chill vibes", 0xFF5BC0BE),
        Manada("buho", "Búho", "🦉", "Lo-fi nocturno", "lofi beats", 0xFF7E8CE0),
        Manada("caballo", "Caballo", "🐎", "Country", "country hits", 0xFFC08552),
        Manada("paloma", "Paloma", "🕊️", "Cristiana", "musica cristiana", 0xFFB8D8FF),
        Manada("elefante", "Elefante", "🐘", "Clásicos de siempre", "80s 90s greatest hits", 0xFFA0A0A0),
    )

    fun byKey(key: String) = all.firstOrNull { it.key == key }
}
