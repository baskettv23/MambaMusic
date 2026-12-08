package com.mambamusic.app.data

/**
 * Los géneros, cada uno con su logo.
 * La búsqueda (query) es lo que se le pide a YouTube Music.
 */
data class Manada(
    val key: String,
    val emoji: String,
    val genre: String,
    val desc: String,
    val query: String,
    val color: Long,
    val christian: Boolean = false,
)

object Manadas {
    val all = listOf(
        Manada("mamba", "🎤", "Reggaetón", "El perreo de siempre y lo nuevo", "reggaeton hits", 0xFF3CEB7E),
        Manada("coqui", "🎺", "Salsa boricua", "Salsa de Puerto Rico", "salsa puerto rico clasicos", 0xFFE8743B),
        Manada("tigre", "💎", "Trap latino", "Trap y urbano", "trap latino", 0xFFFF9F1C),
        Manada("leon", "🎸", "Rock", "Clásicos del rock", "rock classics", 0xFFE8B84A),
        Manada("lobo", "🤘", "Metal", "Guitarras pesadas", "metal hits", 0xFF9AA5B1),
        Manada("aguila", "⭐", "Pop", "Los éxitos del pop", "pop hits", 0xFFFF5D8F),
        Manada("gorila", "🎧", "Hip-hop", "Rap y hip-hop", "hip hop hits", 0xFFB07CFF),
        Manada("pantera", "🎙️", "R&B", "R&B y soul", "r&b hits", 0xFFE05A47),
        Manada("toro", "🪗", "Regional mexicano", "Corridos, banda y norteño", "regional mexicano exitos", 0xFFD9822B),
        Manada("flamenco", "💃", "Bachata", "Bachata para bailar", "bachata exitos", 0xFFFF7FB5),
        Manada("dembow", "🥁", "Dembow", "Dembow dominicano", "dembow dominicano", 0xFFF2C14E),
        Manada("tiburon", "🎛️", "Electrónica", "EDM y house", "electronic dance hits", 0xFF33C3F0),
        Manada("delfin", "🌊", "Chill", "Para relajarse", "chill vibes", 0xFF5BC0BE),
        Manada("buho", "📻", "Lo-fi", "Beats para estudiar", "lofi beats", 0xFF7E8CE0),
        Manada("caballo", "🤠", "Country", "Country americano", "country hits", 0xFFC08552),
        Manada("elefante", "💿", "Clásicos", "Éxitos de los 80 y 90", "80s 90s greatest hits", 0xFFA0A0A0),

        // ---------- Música cristiana ----------
        Manada("paloma", "✝️", "Música cristiana", "Lo más escuchado", "musica cristiana", 0xFF6FA8FF, christian = true),
        Manada("adoracion", "🙌", "Adoración", "Para adorar", "adoracion cristiana", 0xFF8C7BFF, christian = true),
        Manada("alabanzas", "🎶", "Alabanzas", "Alabanzas en español", "alabanzas cristianas", 0xFF4FC3A1, christian = true),
        Manada("urbano-cristiano", "🕊️", "Urbano cristiano", "Reggaetón y trap cristiano", "reggaeton cristiano", 0xFF59B7E8, christian = true),
        Manada("salsa-cristiana", "🎺", "Salsa cristiana", "Salsa para el Señor", "salsa cristiana", 0xFFE09A5B, christian = true),
        Manada("coros", "📖", "Coros e himnos", "Coros de siempre", "coros cristianos pentecostales", 0xFFB9A37A, christian = true),
        Manada("worship", "🎹", "Worship en inglés", "Hillsong, Elevation y más", "christian worship songs", 0xFF9AA7D9, christian = true),
    )

    val genres get() = all.filter { !it.christian }
    val christian get() = all.filter { it.christian }

    fun byKey(key: String) = all.firstOrNull { it.key == key }
}
