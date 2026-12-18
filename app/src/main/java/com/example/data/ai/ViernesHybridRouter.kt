package com.example.data.ai

import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.ViernesMood
import java.text.Normalizer
import java.util.Locale

/**
 * Catálogo local precargado de géneros y modos para el carril instantáneo de Viernes AI
 * (0 tokens / 0 llamadas a Gemini / sin requerir API key).
 *
 * El orden de declaración es relevante: [SONIDERA] precede a [CUMBIA] para que expresiones
 * como "cumbia sonidera" se resuelvan directamente como [SONIDERA].
 */
enum class ViernesLocalPreset(
  val id: String,
  val displayName: String,
  val chipLabel: String,
  val audiusQuery: String,
  val preferredMood: ViernesMood,
  val triggerPhrases: List<String>,
  val localMatchKeywords: List<String>,
  val isDjMode: Boolean = false,
) {
  BELICONAS_REGIONAL(
    id = "local_beliconas_regional",
    displayName = "Beliconas / Regional Mexicano",
    chipLabel = "Beliconas",
    audiusQuery = "regional mexicano corridos",
    preferredMood = ViernesMood.PARTY,
    triggerPhrases =
      listOf(
        "beliconas",
        "belicona",
        "corridos belicos",
        "corridos tumbados",
        "regional mexicano",
        "regional",
        "corridos",
        "banda sinaloense",
        "banda",
        "norteno",
        "sierreno",
        "belico",
        "belicos",
      ),
    localMatchKeywords =
      listOf(
        "belic",
        "regional",
        "corrido",
        "banda",
        "norteno",
        "sierreno",
        "mexican",
        "sierra",
      ),
  ),
  SONIDERA(
    id = "local_sonidera",
    displayName = "Sonidera",
    chipLabel = "Sonidera",
    audiusQuery = "cumbia sonidera",
    preferredMood = ViernesMood.PARTY,
    triggerPhrases =
      listOf(
        "cumbia sonidera",
        "musica sonidera",
        "baile sonidero",
        "sonidera",
        "sonidero",
        "sonideros",
      ),
    localMatchKeywords = listOf("sonider", "cumbia"),
  ),
  SALSA(
    id = "local_salsa",
    displayName = "Salsa",
    chipLabel = "Salsa",
    audiusQuery = "salsa",
    preferredMood = ViernesMood.PARTY,
    triggerPhrases =
      listOf(
        "salsa brava",
        "salsa romantica",
        "salsa clasica",
        "salsa",
        "timba",
      ),
    localMatchKeywords = listOf("salsa", "clave", "carib", "timba", "tropical"),
  ),
  CUMBIA(
    id = "local_cumbia",
    displayName = "Cumbia",
    chipLabel = "Cumbia",
    audiusQuery = "cumbia",
    preferredMood = ViernesMood.PARTY,
    triggerPhrases =
      listOf(
        "cumbia rebajada",
        "cumbia mexicana",
        "cumbia colombiana",
        "cumbias",
        "cumbia",
        "cumbion",
      ),
    localMatchKeywords = listOf("cumbia", "cumbion", "tropical"),
  ),
  BALADAS_POP(
    id = "local_baladas_pop",
    displayName = "Baladas Pop",
    chipLabel = "Baladas Pop",
    audiusQuery = "baladas pop",
    preferredMood = ViernesMood.FOCUS,
    triggerPhrases =
      listOf(
        "baladas pop",
        "balada pop",
        "baladas en espanol",
        "pop romantico",
        "baladas",
        "balada",
        "romanticas",
      ),
    localMatchKeywords = listOf("balada", "pop", "romantic", "acustic"),
  ),
  MODO_DJ(
    id = "local_modo_dj",
    displayName = "Modo DJ",
    chipLabel = "Modo DJ",
    audiusQuery = "dj mix club",
    preferredMood = ViernesMood.PARTY,
    triggerPhrases =
      listOf(
        "modo dj",
        "dj mode",
        "mezcla dj",
        "sesion dj",
        "fiesta dj",
        "dj",
      ),
    localMatchKeywords = listOf("dj", "club", "electronic", "house", "dance", "remix", "synth"),
    isDjMode = true,
  ),
}

/**
 * Decisión determinística de enrutamiento para un comando de Viernes AI.
 */
sealed interface ViernesRouteDecision {
  data class LocalInstant(
    val preset: ViernesLocalPreset,
    val matchedTrigger: String,
    val normalizedPrompt: String,
  ) : ViernesRouteDecision

  data class DelegateToGemini(
    val normalizedPrompt: String,
    val reason: String,
  ) : ViernesRouteDecision
}

/**
 * Resultado unificado del router híbrido de Viernes AI.
 */
sealed interface ViernesHybridExecutionResult {
  data class LocalInstantAction(
    val preset: ViernesLocalPreset,
    val matchedTrigger: String,
    val localMatchedTracks: List<Track>,
    val audiusQuery: String,
  ) : ViernesHybridExecutionResult

  data class GeminiAgentAction(
    val response: GeminiAgentResponse,
  ) : ViernesHybridExecutionResult
}

/**
 * Enrutador híbrido de Viernes AI con carril local instantáneo (0 llamadas a Gemini / 0 tokens).
 *
 * - Intercepta peticiones directas del catálogo local precargado (Beliconas / Regional Mexicano,
 *   Salsa, Cumbia, Sonidera, Baladas Pop y Modo DJ) antes de invocar [GeminiAudioAgentService].
 * - Delega automáticamente a [GeminiAudioAgentService] cuando detecta lenguaje natural complejo,
 *   éxitos recientes, recomendaciones compuestas o calibración acústica / ecualizador.
 */
class ViernesHybridRouter(
  private val geminiAgentService: GeminiAudioAgentService,
) {

  fun classify(rawPrompt: String): ViernesRouteDecision {
    val normalized = normalizePrompt(rawPrompt)
    if (normalized.isEmpty()) {
      return ViernesRouteDecision.DelegateToGemini(
        normalizedPrompt = normalized,
        reason = "empty_prompt",
      )
    }

    // 1. Nunca interceptar calibración acústica, EQ, hardware DSP, éxitos recientes o peticiones compuestas
    if (containsDelegationSignal(normalized)) {
      return ViernesRouteDecision.DelegateToGemini(
        normalizedPrompt = normalized,
        reason = "complex_or_acoustic_intent",
      )
    }

    // 2. Descartar frases conversacionales largas que excedan un comando directo de género/modo
    val cleanedCommand = stripCommandFiller(normalized)
    val wordCount = cleanedCommand.split(" ").count { it.isNotBlank() }
    if (wordCount == 0 || wordCount > MAX_DIRECT_LOCAL_WORDS) {
      return ViernesRouteDecision.DelegateToGemini(
        normalizedPrompt = normalized,
        reason = "natural_language_sentence",
      )
    }

    // 3. Buscar coincidencia exacta o por límite de palabra en el catálogo local precargado
    for (preset in ViernesLocalPreset.entries) {
      val matched = findTriggerMatch(cleanedCommand, preset.triggerPhrases)
      if (matched != null) {
        // Evitar falsos positivos si quedan muchas palabras no relacionadas (petición compuesta)
        val residual = removeMatchedTrigger(cleanedCommand, matched)
        val residualWords = residual.split(" ").filter { it.isNotBlank() && it !in ALLOWED_RESIDUAL_WORDS }
        if (residualWords.isEmpty()) {
          return ViernesRouteDecision.LocalInstant(
            preset = preset,
            matchedTrigger = matched,
            normalizedPrompt = normalized,
          )
        }
      }
    }

    return ViernesRouteDecision.DelegateToGemini(
      normalizedPrompt = normalized,
      reason = "no_local_preset_match",
    )
  }

  /**
   * Filtra pistas locales existentes que coincidan con el género/modo solicitado sin usar red.
   */
  fun findMatchingLocalTracks(
    preset: ViernesLocalPreset,
    allTracks: List<Track>,
    offlineModeEnabled: Boolean,
  ): List<Track> {
    val eligible =
      allTracks.filter { track ->
        track.source != TrackSource.STREAM && (!offlineModeEnabled || track.source != TrackSource.STREAM)
      }
    if (eligible.isEmpty()) return emptyList()

    if (preset.isDjMode) {
      // En Modo DJ priorizamos pistas locales con mayor energía/BPM para mezcla continua
      return eligible.sortedByDescending { it.energy * 100f + it.bpm * 0.25f }
    }

    return eligible.filter { track ->
      val haystack =
        normalizePrompt("${track.title} ${track.artist} ${track.album} ${track.genre}")
      preset.localMatchKeywords.any { kw -> haystack.contains(kw) }
    }
  }

  /**
   * Enruta un comando de Viernes AI:
   * - Carril local instantáneo: retorna [ViernesHybridExecutionResult.LocalInstantAction] sin tocar
   *   [GeminiAudioAgentService] ni exigir clave de API.
   * - Carril Gemini: delega íntegramente a [GeminiAudioAgentService.sendCommand].
   */
  suspend fun routeCommand(
    apiKey: String?,
    userPrompt: String,
    context: GeminiAudioAgentContext,
    localTracks: List<Track>,
    offlineModeEnabled: Boolean,
    policy: GeminiExecutionPolicy = GeminiExecutionPolicy.FastWithFallback(),
  ): Result<ViernesHybridExecutionResult> {
    return when (val decision = classify(userPrompt)) {
      is ViernesRouteDecision.LocalInstant -> {
        val localMatches =
          findMatchingLocalTracks(
            preset = decision.preset,
            allTracks = localTracks,
            offlineModeEnabled = offlineModeEnabled,
          )
        Result.success(
          ViernesHybridExecutionResult.LocalInstantAction(
            preset = decision.preset,
            matchedTrigger = decision.matchedTrigger,
            localMatchedTracks = localMatches,
            audiusQuery = decision.preset.audiusQuery,
          )
        )
      }

      is ViernesRouteDecision.DelegateToGemini -> {
        geminiAgentService
          .sendCommand(
            apiKey = apiKey,
            userPrompt = userPrompt,
            context = context,
            policy = policy,
          )
          .map { response -> ViernesHybridExecutionResult.GeminiAgentAction(response) }
      }
    }
  }

  companion object {
    private const val MAX_DIRECT_LOCAL_WORDS = 5

    private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Términos que siempre deben delegarse a Gemini (calibración DSP/EQ, éxitos recientes,
     * recomendaciones compuestas o análisis natural).
     */
    private val DELEGATION_KEYWORDS =
      listOf(
        // Calibración acústica / DSP / hardware
        "ecualizador",
        "eq",
        "banda",
        "bandas",
        "calibra",
        "calibrar",
        "calibracion",
        "frecuencia",
        "frecuencias",
        "hz",
        "khz",
        "db",
        "bass",
        "subgrave",
        "subgraves",
        "graves",
        "agudos",
        "medios",
        "thx",
        "360",
        "epicenter",
        "preamp",
        "limitador",
        "saturacion",
        "distorsion",
        "audifonos",
        "auriculares",
        "bluetooth",
        "altavoz",
        "dac",
        "acustica",
        "acustico",
        // Éxitos recientes / descubrimiento temporal
        "exitos",
        "recientes",
        "reciente",
        "nuevo",
        "nuevos",
        "novedades",
        "estrenos",
        "tendencias",
        "momento",
        "actuales",
        "hits",
        "top",
        "2024",
        "2025",
        "2026",
        // Recomendaciones compuestas / lenguaje natural complejo
        "recomienda",
        "recomiendame",
        "recomendacion",
        "sugiere",
        "sugiereme",
        "combina",
        "combinando",
        "hibrida",
        "hibrido",
        "parecido",
        "similar",
        "como",
        "pero",
        "mientras",
        "entrenar",
        "manejar",
        "concentrar",
        "concentrarme",
        "estudiar",
        "dormir",
        "relajante",
        "ambiente",
        "produccion",
        "ajusta",
        "ajustando",
        "optimiza",
        "optimizar",
        "que",
        "cual",
        "cuales",
        "por",
      )

    /**
     * Prefijos y rellenos comunes de un comando directo de reproducción local.
     */
    private val LEADING_FILLER_PHRASES =
      listOf(
        "por favor",
        "quiero escuchar",
        "ponme musica de",
        "pon musica de",
        "reproduce musica de",
        "toca musica de",
        "buscar en audius",
        "busca en audius",
        "ponme unas",
        "ponme unos",
        "ponme una",
        "ponme un",
        "ponme el",
        "ponme la",
        "ponme",
        "pon unas",
        "pon unos",
        "pon una",
        "pon un",
        "pon el",
        "pon la",
        "pon",
        "reproduce unas",
        "reproduce unos",
        "reproduce el",
        "reproduce la",
        "reproduce",
        "activa el",
        "activa la",
        "activar el",
        "activar",
        "activa",
        "inicia el",
        "inicia la",
        "iniciar",
        "inicia",
        "busca",
        "buscar",
        "escuchar",
        "musica de",
        "musica",
        "genero",
        "play",
      )

    private val ALLOWED_RESIDUAL_WORDS =
      setOf(
        "de",
        "la",
        "el",
        "los",
        "las",
        "un",
        "una",
        "unas",
        "unos",
        "en",
        "audius",
        "local",
        "ahora",
        "ya",
        "favor",
        "mi",
        "mis",
        "modo",
        "mix",
        "musica",
      )

    fun normalizePrompt(raw: String): String {
      val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
      val withoutAccents = DIACRITICS_REGEX.replace(decomposed, "")
      val alnum = NON_ALNUM_REGEX.replace(withoutAccents, " ")
      return MULTI_SPACE_REGEX.replace(alnum, " ").trim()
    }

    private fun containsDelegationSignal(normalized: String): Boolean {
      val tokens = normalized.split(" ").toSet()
      if (DELEGATION_KEYWORDS.any { it in tokens }) return true
      // Conjunción "y" suele indicar intención compuesta ("salsa y calibra bajos", "cumbia y baladas")
      if ("y" in tokens && normalized.split(" ").size >= 3) return true
      return false
    }

    private fun stripCommandFiller(normalized: String): String {
      var current = normalized
      var changed = true
      while (changed) {
        changed = false
        for (prefix in LEADING_FILLER_PHRASES) {
          if (current == prefix) {
            current = ""
            changed = true
            break
          }
          if (current.startsWith("$prefix ")) {
            current = current.removePrefix("$prefix ").trim()
            changed = true
            break
          }
        }
        if (current.endsWith(" por favor")) {
          current = current.removeSuffix(" por favor").trim()
          changed = true
        }
      }
      return current
    }

    private fun findTriggerMatch(cleaned: String, triggers: List<String>): String? {
      for (trigger in triggers) {
        if (cleaned == trigger) return trigger
        val regex = Regex("(^|\\s)${Regex.escape(trigger)}(\\s|$)")
        if (regex.containsMatchIn(cleaned)) return trigger
      }
      return null
    }

    private fun removeMatchedTrigger(cleaned: String, matched: String): String {
      val regex = Regex("(^|\\s)${Regex.escape(matched)}(\\s|$)")
      return MULTI_SPACE_REGEX.replace(regex.replaceFirst(cleaned, " "), " ").trim()
    }
  }
}
