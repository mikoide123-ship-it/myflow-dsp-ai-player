package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Track
import com.example.ui.theme.Gemini4Blue
import com.example.ui.theme.Gemini4Coral
import com.example.ui.theme.Gemini4Iris
import com.example.ui.theme.Gemini4Periwinkle
import com.example.ui.theme.GoogleBlueAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithHairline

/**
 * Datos reales de un mix generado localmente a partir de la biblioteca (artista o género).
 */
data class PersonalMixItem(
  val id: String,
  val label: String,
  val subtitle: String,
  val accentColor: Color,
  val tracks: List<Track>,
)

/**
 * Tarjeta editorial de género musical para la cuadrícula de Exploración / Búsqueda.
 */
data class GenreBrowseCard(
  val id: String,
  val title: String,
  val query: String,
  val gradientStart: Color,
  val gradientEnd: Color,
  val icon: ImageVector,
)

private val MIX_ACCENTS =
  listOf(
    Color(0xFFF48FB1), // Rosa pastel / coral Gemini
    Color(0xFF8CE99A), // Verde menta vibrante
    Color(0xFF90B8FF), // Azul pervinca Gemini 4
    Color(0xFFC0A3F7), // Iris violeta Gemini 4
    Color(0xFFFFD43B), // Ámbar cálido
  )

fun buildPersonalMixes(
  artists: Map<String, List<Track>>,
  tracks: List<Track>,
): List<PersonalMixItem> {
  val artistMixes =
    artists.entries
      .filter { it.key.isNotBlank() && it.value.isNotEmpty() }
      .sortedByDescending { it.value.size }
      .take(4)
      .mapIndexed { idx, (artist, list) ->
        val sampleArtists = list.map { it.artist }.distinct().joinToString(", ")
        PersonalMixItem(
          id = "mix_artist_$artist",
          label = artist,
          subtitle = "$sampleArtists · ${list.size} pistas",
          accentColor = MIX_ACCENTS[idx % MIX_ACCENTS.size],
          tracks = list,
        )
      }

  if (artistMixes.size >= 2) return artistMixes

  val genreMixes =
    tracks
      .groupBy { it.genre.ifBlank { "General" } }
      .entries
      .filter { it.value.isNotEmpty() }
      .sortedByDescending { it.value.size }
      .take(4)
      .mapIndexed { idx, (genre, list) ->
        PersonalMixItem(
          id = "mix_genre_$genre",
          label = genre,
          subtitle = "${list.size} canciones en tu biblioteca",
          accentColor = MIX_ACCENTS[(idx + 2) % MIX_ACCENTS.size],
          tracks = list,
        )
      }

  return (artistMixes + genreMixes).distinctBy { it.id }.take(5)
}

fun buildGenreBrowseCards(tracks: List<Track>): List<GenreBrowseCard> {
  val detectedGenres =
    tracks
      .mapNotNull { it.genre.trim().takeIf { g -> g.isNotEmpty() && !g.equals("unknown", true) } }
      .groupingBy { it }
      .eachCount()
      .entries
      .sortedByDescending { it.value }
      .map { it.key }

  val curatedDefaults =
    listOf("Música Mexicana", "Rock", "Hip-Hop", "Pop", "Electrónica", "Urbano")

  val titles = (detectedGenres + curatedDefaults).distinctBy { it.lowercase() }.take(6)
  val palettes =
    listOf(
      Color(0xFFFF7A29) to Color(0xFFB3127A),
      Color(0xFF9F1239) to Color(0xFF4C0519),
      Color(0xFF6D28D9) to Color(0xFF1D4ED8),
      Color(0xFFC026D3) to Color(0xFF9D174D),
      Color(0xFF0284C7) to Color(0xFF1E3A8A),
      Color(0xFF059669) to Color(0xFF064E3B),
    )
  val icons =
    listOf(
      Icons.Outlined.Radio,
      Icons.Outlined.GraphicEq,
      Icons.Outlined.Headphones,
      Icons.Outlined.AutoAwesome,
      Icons.Outlined.Album,
      Icons.Outlined.MusicNote,
    )

  return titles.mapIndexed { idx, title ->
    val (c1, c2) = palettes[idx % palettes.size]
    GenreBrowseCard(
      id = "genre_${idx}_$title",
      title = title,
      query = title,
      gradientStart = c1,
      gradientEnd = c2,
      icon = icons[idx % icons.size],
    )
  }
}

@Composable
fun EditorialSectionHeader(
  title: String,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.3).sp,
      color = InkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (actionLabel != null && onActionClick != null) {
      Text(
        text = actionLabel,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = Gemini4Periwinkle,
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .clickable(onClick = onActionClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
fun AlbumsForYouCarousel(
  albums: Map<String, List<Track>>,
  onSelectAlbum: (String) -> Unit,
  onSeeAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val itemsList = albums.entries.toList().take(10)
  if (itemsList.isEmpty()) return

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    EditorialSectionHeader(
      title = "Álbumes para ti",
      actionLabel = if (albums.size > 2) "VER MÁS" else null,
      onActionClick = onSeeAll,
    )

    LazyRow(
      contentPadding = PaddingValues(horizontal = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(itemsList, key = { "home_album_${it.key}" }) { (album, list) ->
        val sample = list.firstOrNull()
        Column(
          modifier =
            Modifier.width(150.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onSelectAlbum(album) },
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          if (sample != null) {
            TrackArtwork(
              track = sample,
              size = 150.dp,
              cornerRadius = 14.dp,
              shadowElevation = 6.dp,
            )
          } else {
            Box(
              modifier =
                Modifier.size(150.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color(0xFF12141B)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Outlined.Album, contentDescription = null, tint = InkSecondary)
            }
          }
          Text(
            text = album,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = sample?.artist ?: "${list.size} pistas",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun PersonalMixesCarousel(
  mixes: List<PersonalMixItem>,
  onPlayMix: (PersonalMixItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (mixes.isEmpty()) return

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    EditorialSectionHeader(title = "Mis mixes")

    LazyRow(
      contentPadding = PaddingValues(horizontal = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(mixes, key = { it.id }) { mix ->
        val sample = mix.tracks.firstOrNull()
        val cardShape = RoundedCornerShape(16.dp)
        Column(
          modifier =
            Modifier.width(162.dp)
              .clip(cardShape)
              .clickable { onPlayMix(mix) },
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Box(
            modifier =
              Modifier.size(162.dp)
                .clip(cardShape)
                .border(0.75.dp, MonolithHairline, cardShape),
          ) {
            if (sample != null) {
              TrackArtwork(
                track = sample,
                size = 162.dp,
                cornerRadius = 16.dp,
                shadowElevation = 6.dp,
              )
            } else {
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .background(
                      Brush.linearGradient(
                        listOf(mix.accentColor.copy(alpha = 0.35f), Color(0xFF0A0C12))
                      )
                    )
              )
            }

            // Velo oscuro inferior para legibilidad editorial estilo Amazon Music
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors =
                        listOf(
                          Color.Black.copy(alpha = 0.16f),
                          Color.Black.copy(alpha = 0.25f),
                          Color.Black.copy(alpha = 0.88f),
                        )
                    )
                  )
            )

            // Marca sutil "MyFlow" superior derecha
            Text(
              text = "MyFlow",
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White.copy(alpha = 0.85f),
              modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            )

            // Título bicolor sobre portada: "Mi mix de " + artista/género en acento
            Text(
              text =
                buildAnnotatedString {
                  withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                    append("Mi mix de ")
                  }
                  withStyle(SpanStyle(color = mix.accentColor, fontWeight = FontWeight.ExtraBold)) {
                    append(mix.label)
                  }
                },
              fontSize = 16.sp,
              lineHeight = 19.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            )
          }

          Text(
            text = "Mi mix de ${mix.label}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = mix.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun RecentLikesColumnsCarousel(
  title: String,
  subtitle: String,
  tracks: List<Track>,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onSeeAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (tracks.isEmpty()) return
  val columns = tracks.take(12).chunked(3)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      EditorialSectionHeader(
        title = title,
        actionLabel = "VER MÁS",
        onActionClick = onSeeAll,
      )
      Row(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Lock,
          contentDescription = null,
          tint = InkTertiary,
          modifier = Modifier.size(13.dp),
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
        )
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      items(columns.indices.toList(), key = { "likes_col_$it" }) { colIdx ->
        val colTracks = columns[colIdx]
        Column(
          modifier = Modifier.width(288.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          colTracks.forEach { track ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onPlayTrack(track, tracks) }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(modifier = Modifier.size(52.dp)) {
                TrackArtwork(track = track, size = 52.dp, cornerRadius = 10.dp)
                // Emblema circular de aleatorio superpuesto (esquina inferior izquierda)
                Box(
                  modifier =
                    Modifier.align(Alignment.BottomStart)
                      .padding(3.dp)
                      .size(20.dp)
                      .clip(CircleShape)
                      .background(Color.Black.copy(alpha = 0.72f))
                      .border(1.dp, GoogleBlueAccent.copy(alpha = 0.85f), CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                  )
                }
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = track.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = InkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = track.artist,
                  style = MaterialTheme.typography.bodySmall,
                  color = InkSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              IconButton(
                onClick = { onToggleFavorite(track) },
                modifier = Modifier.size(38.dp),
              ) {
                Icon(
                  imageVector =
                    if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                  contentDescription = "Favorito",
                  tint = if (track.isFavorite) GoogleBlueAccent else InkTertiary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun GenreBrowseGrid(
  genres: List<GenreBrowseCard>,
  onSelectGenre: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val rows = genres.chunked(2)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    EditorialSectionHeader(title = "Música por género")

    Column(
      modifier = Modifier.padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      rows.forEach { rowItems ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          rowItems.forEach { card ->
            val cardShape = RoundedCornerShape(14.dp)
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(82.dp)
                  .clip(cardShape)
                  .background(
                    Brush.linearGradient(listOf(card.gradientStart, card.gradientEnd))
                  )
                  .border(0.75.dp, Color.White.copy(alpha = 0.14f), cardShape)
                  .clickable { onSelectGenre(card.query) }
                  .padding(horizontal = 14.dp, vertical = 12.dp)
                  .testTag("genre_card_${card.id}"),
            ) {
              Icon(
                imageVector = card.icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.24f),
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .size(48.dp)
                    .alpha(0.95f),
              )
              Text(
                text = card.title,
                fontSize = 14.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.CenterStart).padding(end = 36.dp),
              )
            }
          }
          if (rowItems.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
fun MyLikesHeroHeader(
  trackCount: Int,
  onShufflePlay: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .clip(RoundedCornerShape(22.dp))
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                Gemini4Iris.copy(alpha = 0.42f),
                Gemini4Blue.copy(alpha = 0.28f),
                Gemini4Coral.copy(alpha = 0.20f),
                MonolithBlack,
              )
          )
        )
        .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
        .padding(20.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Mis Likes",
          fontSize = 28.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = (-0.5).sp,
          color = InkPrimary,
        )
        Text(
          text = "Privada · $trackCount canciones",
          style = MaterialTheme.typography.bodySmall,
          color = InkPrimary.copy(alpha = 0.78f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Favorite,
              contentDescription = null,
              tint = GoogleBlueAccent,
              modifier = Modifier.size(17.dp),
            )
          }
          Text(
            text = "Guardadas localmente",
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary.copy(alpha = 0.72f),
          )
        }

        Button(
          onClick = onShufflePlay,
          enabled = trackCount > 0,
          shape = RoundedCornerShape(50),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = GoogleBlueAccent,
              contentColor = MonolithBlack,
              disabledContainerColor = Color.White.copy(alpha = 0.14f),
              disabledContentColor = InkSecondary,
            ),
          contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
          modifier = Modifier.testTag("favorites_shuffle_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Shuffle,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Modo aleatorio",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
          )
        }
      }
    }
  }
}
