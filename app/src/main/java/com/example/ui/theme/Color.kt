package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// SISTEMA DE DISEÑO UNIFICADO: "OBSIDIAN MONOLITH"
// Inspirado en minimalismo industrial de Bang & Olufsen, Sonos y Linear.
// Cero colores neón (rosa, cian, morado, naranja) en toda la aplicación.
// =============================================================================

// Lienzo base Dark Obsidian (#000000, #050506, #0B0D12)
val MonolithBlack = Color(0xFF000000)
val MonolithCanvas = Color(0xFF050506)

// Superficies elevadas arquitectónicas
val MonolithSurface = Color(0xFF0B0D12)
val MonolithSurfaceActive = Color(0xFF15171D)
val MonolithSelectedSurface = Color(0xFF171A21)
val MonolithDockSurface = Color(0xFF0B0D12)
val MonolithBottomBar = Color(0xF0050506) // #050506 al 94%

// Alias semánticos Dark Obsidian
val DarkObsidianBlack = MonolithBlack
val DarkObsidianCanvas = MonolithCanvas
val DarkObsidianSurface = MonolithSurface

// Bordes arquitectónicos y divisores
val MonolithHairline = Color(0x14FFFFFF) // Color.White al 8% (0.75.dp)
val MonolithHairlineSelected = Color(0x2EFFFFFF) // Color.White al 18%
val MonolithHairlineStrong = Color(0x47FFFFFF) // Color.White al 28%
val MonolithDivider = Color(0x0FFFFFFF) // Color.White al 6%
val MonolithGuideLine = Color(0x0DFFFFFF) // Color.White al 5%

// Jerarquía de tinta
val InkPrimary = Color(0xFFFFFFFF) // Títulos y acción principal
val InkSecondary = Color(0xFFA1A7B3) // Subtítulos y descripciones
val InkMuted = Color(0xFF8A909E) // Frases breves de tarjeta
val InkNavInactive = Color(0xFF787F8E) // Pestañas inactivas
val InkSectionLabel = Color(0xFF717886) // Etiquetas de sección en mayúsculas
val InkTertiary = Color(0xFF5E6472) // Etiquetas secundarias y numeración
val InkDockIcon = Color(0xFFE2E6EE) // Íconos del dock flotante del Reproductor

// Acento único en toda la aplicación: Marfil + Titanio metálico
val IvoryAccent = Color(0xFFF5F5F7)
val TitaniumAccent = Color(0xFFC4CCD6)
val TitaniumMuted = Color(0xFF454B57)

// Micro-acento lujo 2%: Rosa cuarzo sobrio y translúcido (prohibido magenta neón)
val RoseQuartz = Color(0xFFECA8BA)
val RoseHighlight = Color(0xFFFFE4EC)

// Error sobrio desaturado (únicamente para validación de formularios)
val MonolithError = Color(0xFFD48A8A)

// =============================================================================
// ACENTO UNIFICADO: AZUL GEMINI + MATERIALES TITANIO / CRISTAL ZAFIRO HI-FI 3D
// =============================================================================
val GeminiBlue = Color(0xFF4F8EF7)
val GeminiBlueLight = Color(0xFF8AB4F8)
val GeminiBlueDeep = Color(0xFF2B5FC2)
val GeminiBlueSurface = Color(0xFF0E1624)
val GeminiBlueBorder = Color(0x474F8EF7) // 28% alpha
val GeminiBlueBorderSubtle = Color(0x334F8EF7) // 20% alpha
val GeminiBlueGlow = Color(0x404F8EF7) // 25% alpha
val ObsidianGlassSurface = Color(0xFF0B0B0E)
val TitaniumBezelLight = Color(0xFF6B7382)
val TitaniumBezelMid = Color(0xFF2A2F3A)
val TitaniumBezelDark = Color(0xFF0D0F14)
val SapphireGlassTop = Color(0xFF151923)
val SapphireGlassBottom = Color(0xFF050609)

