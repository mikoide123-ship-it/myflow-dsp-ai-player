package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// SISTEMA DE DISEÑO UNIFICADO: "GOOGLE BLACK OLED" (OBSIDIAN MONOLITH)
// Negro puro OLED (#000000), superficies tonales de precisión estilo Pixel / Material 3
// y acentos sobrios Google Blue / Ice Cyan + micro-acento rosa cuarzo.
// =============================================================================

// Lienzo base Pure Black OLED (#000000)
val MonolithBlack = Color(0xFF000000)
val MonolithCanvas = Color(0xFF050608)

// Superficies tonales elevadas OLED (Google Pixel Dark)
val MonolithSurface = Color(0xFF0C0E12)
val MonolithSurfaceActive = Color(0xFF151820)
val MonolithSelectedSurface = Color(0xFF1A1E28)
val MonolithDockSurface = Color(0xFF0A0C10)
val MonolithBottomBar = Color(0xF5000000) // Negro OLED al 96%

// Alias semánticos Dark Obsidian / OLED
val DarkObsidianBlack = MonolithBlack
val DarkObsidianCanvas = MonolithCanvas
val DarkObsidianSurface = MonolithSurface

// Superficies OLED adicionales para hojas y tarjetas pro
val OledSheetBackdrop = Color(0xFF050608)
val OledCardSurface = Color(0xFF0E1015)
val OledCardElevated = Color(0xFF151820)
val OledRailSurface = Color(0xFF08090C)

// Bordes arquitectónicos hairline
val MonolithHairline = Color(0x1AFFFFFF) // Blanco al 10%
val MonolithHairlineSelected = Color(0x33FFFFFF) // Blanco al 20%
val MonolithHairlineStrong = Color(0x4DFFFFFF) // Blanco al 30%
val MonolithDivider = Color(0x12FFFFFF) // Blanco al 7%
val MonolithGuideLine = Color(0x0DFFFFFF) // Blanco al 5%

// Jerarquía de tinta de alto contraste OLED
val InkPrimary = Color(0xFFFFFFFF) // Títulos y acción principal
val InkSecondary = Color(0xFFB0B7C3) // Subtítulos y descripciones
val InkMuted = Color(0xFF8E96A4) // Frases breves de tarjeta
val InkNavInactive = Color(0xFF7D8594) // Pestañas inactivas
val InkSectionLabel = Color(0xFF788294) // Etiquetas de sección en mayúsculas
val InkTertiary = Color(0xFF636B7A) // Etiquetas secundarias y numeración
val InkDockIcon = Color(0xFFE6EAF2) // Íconos del dock flotante del Reproductor

// Acentos Gemini 4 (azul pervinca luminoso + iris violeta + chispa coral sobre OLED)
val GoogleBlueAccent = Color(0xFF90B8FF) // Acento primario Gemini 4 para OLED
val GoogleBlueContainer = Color(0xFF17233D) // Contenedor tonal índigo-azul profundo
val GoogleBlueBorder = Color(0x529B72CB) // Borde sutil iris Gemini 4
val GoogleCyanAccent = Color(0xFF7AD3FF) // Acento frío secundario DSP / Antigravity
val GoogleGreenAccent = Color(0xFF81C995) // Estado activo / verificado sobrio
val Gemini4Blue = Color(0xFF4285F4)
val Gemini4Periwinkle = Color(0xFFA8C7FA)
val Gemini4Iris = Color(0xFF9B72CB)
val Gemini4Coral = Color(0xFFD96570)

// Paleta oficial Google Play Original (para Ficha Técnica y emblema prismático)
val GooglePlayBlue = Color(0xFF4285F4)
val GooglePlayGreen = Color(0xFF34A853)
val GooglePlayYellow = Color(0xFFFBBC04)
val GooglePlayRed = Color(0xFFEA4335)
val GooglePlayStoreGreen = Color(0xFF01875F)

// Acento metálico neutro: Marfil + Titanio
val IvoryAccent = Color(0xFFF5F7FA)
val TitaniumAccent = Color(0xFFC6CED8)
val TitaniumMuted = Color(0xFF454D5B)

// Micro-acento lujo: Rosa cuarzo sobrio y translúcido
val RoseQuartz = Color(0xFFECA8BA)
val RoseHighlight = Color(0xFFFFE4EC)

// Error sobrio Material 3 Dark
val MonolithError = Color(0xFFF28B82)
