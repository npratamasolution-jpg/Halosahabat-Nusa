package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private const val MAP_BG_HEX = 0xFFE8EAED
private const val GMAPS_RED = 0xFFEA4335
private const val GMAPS_RED_DARK = 0xFFB31412
private const val GMAPS_BLUE = 0xFF1A73E8
private const val GMAPS_BLUE_FILL = 0xFF4285F4
private const val GMAPS_TEXT = 0xFF3C4043

private data class TileCoord(
  val z: Int,
  val x: Int,
  val y: Int,
  val wrappedX: Int,
  val offsetX: Int,
  val offsetY: Int,
)

@Composable
fun GoogleMapTileView(
  latitude: Double,
  longitude: Double,
  modifier: Modifier = Modifier,
  accuracyMeters: Float = 0f,
  initialZoom: Int = 17,
  interactive: Boolean = false,
  showControls: Boolean = false,
  onLocationChanged: ((Double, Double) -> Unit)? = null,
) {
  var zoom by remember(initialZoom) { mutableIntStateOf(initialZoom.coerceIn(5, 19)) }
  var isSatellite by remember { mutableStateOf(false) }

  val currentLat by rememberUpdatedState(latitude)
  val currentLng by rememberUpdatedState(longitude)
  val currentOnChange by rememberUpdatedState(onLocationChanged)

  val density = LocalDensity.current
  val tileSizePx = remember(density) { (256f * density.density.coerceIn(1f, 1.5f)).roundToInt() }

  BoxWithConstraints(
    modifier = modifier
      .background(Color(MAP_BG_HEX))
      .clipToBounds(),
  ) {
    val viewportW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
    val viewportH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

    val (worldX, worldY) = latLngToWorld(latitude, longitude, zoom)
    val n = 2.0.pow(zoom)
    val nInt = n.toInt().coerceAtLeast(1)

    val centerScreenX = viewportW / 2f
    val centerScreenY = viewportH / 2f

    val minTx = floor(worldX - centerScreenX / tileSizePx).toInt()
    val maxTx = ceil(worldX + centerScreenX / tileSizePx).toInt()
    val minTy = floor(worldY - centerScreenY / tileSizePx).toInt()
    val maxTy = ceil(worldY + centerScreenY / tileSizePx).toInt()

    val tiles = buildList {
      for (ty in minTy..maxTy) {
        if (ty < 0 || ty >= nInt) continue
        for (tx in minTx..maxTx) {
          val wrappedX = ((tx % nInt) + nInt) % nInt
          val ox = ((tx - worldX) * tileSizePx + centerScreenX).roundToInt()
          val oy = ((ty - worldY) * tileSizePx + centerScreenY).roundToInt()
          add(TileCoord(zoom, tx, ty, wrappedX, ox, oy))
        }
      }
    }

    val tileLayerModifier = if (interactive && onLocationChanged != null) {
      Modifier
        .fillMaxSize()
        .pointerInput(zoom, viewportW, viewportH, tileSizePx) {
          detectTapGestures { tapOffset ->
            val (wx, wy) = latLngToWorld(currentLat, currentLng, zoom)
            val newWx = wx + (tapOffset.x - centerScreenX) / tileSizePx
            val newWy = (wy + (tapOffset.y - centerScreenY) / tileSizePx).coerceIn(0.0, n)
            val (newLat, newLng) = worldToLatLng(newWx, newWy, zoom)
            currentOnChange?.invoke(newLat, newLng)
          }
        }
        .pointerInput(zoom, tileSizePx) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            val (wx, wy) = latLngToWorld(currentLat, currentLng, zoom)
            val newWx = wx - dragAmount.x / tileSizePx
            val newWy = (wy - dragAmount.y / tileSizePx).coerceIn(0.0, n)
            val (newLat, newLng) = worldToLatLng(newWx, newWy, zoom)
            currentOnChange?.invoke(newLat, newLng)
          }
        }
    } else {
      Modifier.fillMaxSize()
    }

    Box(modifier = tileLayerModifier) {
      val context = LocalContext.current
      val layerCode = if (isSatellite) "y" else "m"

      tiles.forEach { tile ->
        key("${layerCode}_${tile.z}_${tile.x}_${tile.y}") {
          val primaryUrl = remember(layerCode, tile.z, tile.wrappedX, tile.y) {
            val server = (tile.wrappedX + tile.y).mod(4)
            "https://mt$server.google.com/vt/lyrs=$layerCode&hl=id&x=${tile.wrappedX}&y=${tile.y}&z=${tile.z}"
          }
          val fallbackUrl = remember(tile.z, tile.wrappedX, tile.y) {
            "https://a.basemaps.cartocdn.com/rastertiles/voyager/${tile.z}/${tile.wrappedX}/${tile.y}.png"
          }
          var useFallback by remember(primaryUrl) { mutableStateOf(false) }

          val imageRequest = remember(context, primaryUrl, fallbackUrl, useFallback) {
            ImageRequest.Builder(context)
              .data(if (useFallback) fallbackUrl else primaryUrl)
              .setHeader("User-Agent", "Mozilla/5.0 (Android) HalosahabatNusa/1.0")
              .crossfade(false)
              .build()
          }

          AsyncImage(
            model = imageRequest,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            onError = {
              if (!useFallback) useFallback = true
            },
            modifier = Modifier
              .offset { IntOffset(tile.offsetX, tile.offsetY) }
              .size(with(density) { tileSizePx.toDp() }),
          )
        }
      }

      // Google Maps accuracy halo, blue GPS dot, and red drop pin
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)

        if (accuracyMeters > 0f) {
          val latRad = Math.toRadians(latitude.coerceIn(-85.0511, 85.0511))
          val metersPerTilePx = (156543.03392 * cos(latRad) / 2.0.pow(zoom)) * (256.0 / tileSizePx)
          val rawRadius = (accuracyMeters / metersPerTilePx).toFloat()
          val radiusPx = rawRadius.coerceIn(14f, size.minDimension * 0.42f)
          drawCircle(
            color = Color(GMAPS_BLUE_FILL).copy(alpha = 0.16f),
            radius = radiusPx,
            center = center,
          )
          drawCircle(
            color = Color(GMAPS_BLUE).copy(alpha = 0.65f),
            radius = radiusPx,
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
          )
        }

        // Blue GPS dot with white ring
        drawCircle(
          color = Color.White,
          radius = 7.dp.toPx(),
          center = center,
        )
        drawCircle(
          color = Color(GMAPS_BLUE),
          radius = 4.8.dp.toPx(),
          center = center,
        )

        // Classic Google Maps red drop pin anchored above center
        val pinH = 38.dp.toPx()
        val pinW = 28.dp.toPx()
        val tipY = center.y
        val headCenterY = tipY - pinH * 0.62f
        val headRadius = pinW / 2f

        // Ground shadow ellipse
        drawOval(
          color = Color.Black.copy(alpha = 0.22f),
          topLeft = Offset(center.x - 7.dp.toPx(), tipY - 2.5.dp.toPx()),
          size = androidx.compose.ui.geometry.Size(14.dp.toPx(), 5.dp.toPx()),
        )

        val pinPath = Path().apply {
          moveTo(center.x, tipY)
          cubicTo(
            center.x - headRadius * 0.3f, tipY - pinH * 0.28f,
            center.x - headRadius, headCenterY + headRadius * 0.55f,
            center.x - headRadius, headCenterY,
          )
          cubicTo(
            center.x - headRadius, headCenterY - headRadius * 1.05f,
            center.x + headRadius, headCenterY - headRadius * 1.05f,
            center.x + headRadius, headCenterY,
          )
          cubicTo(
            center.x + headRadius, headCenterY + headRadius * 0.55f,
            center.x + headRadius * 0.3f, tipY - pinH * 0.28f,
            center.x, tipY,
          )
          close()
        }
        drawPath(path = pinPath, color = Color(GMAPS_RED))
        drawCircle(
          color = Color(GMAPS_RED_DARK),
          radius = headRadius * 0.38f,
          center = Offset(center.x, headCenterY),
        )
      }
    }

    if (showControls) {
      // Top-right Google Maps style Peta / Satelit switcher
      Surface(
        color = Color.White.copy(alpha = 0.96f),
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .background(if (!isSatellite) Color(GMAPS_BLUE) else Color.White)
              .clickable { isSatellite = false }
              .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Text(
              text = "Peta",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (!isSatellite) Color.White else Color(GMAPS_TEXT),
            )
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .background(if (isSatellite) Color(GMAPS_BLUE) else Color.White)
              .clickable { isSatellite = true }
              .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Text(
              text = "Satelit",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (isSatellite) Color.White else Color(GMAPS_TEXT),
            )
          }
        }
      }

      // Bottom-right Zoom +/- buttons
      Surface(
        color = Color.White.copy(alpha = 0.96f),
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(10.dp),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clickable(enabled = zoom < 19) { zoom = (zoom + 1).coerceAtMost(19) }
              .padding(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = "Perbesar Peta",
              tint = Color(GMAPS_TEXT),
              modifier = Modifier.size(20.dp),
            )
          }
          HorizontalDivider(color = Color(0xFFDADCE0), modifier = Modifier.size(width = 36.dp, height = 1.dp))
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clickable(enabled = zoom > 5) { zoom = (zoom - 1).coerceAtLeast(5) }
              .padding(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Remove,
              contentDescription = "Perkecil Peta",
              tint = Color(GMAPS_TEXT),
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Bottom-left subtle badge
      Surface(
        color = Color.White.copy(alpha = 0.92f),
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 2.dp,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(10.dp),
      ) {
        Text(
          text = "Google Maps",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = Color(GMAPS_TEXT),
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
      }
    }
  }
}

private fun latLngToWorld(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
  val n = 2.0.pow(zoom)
  val x = ((lng + 180.0) / 360.0) * n
  val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
  val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
  return x to y
}

private fun worldToLatLng(worldX: Double, worldY: Double, zoom: Int): Pair<Double, Double> {
  val n = 2.0.pow(zoom)
  val lng = (((worldX / n) * 360.0 - 180.0) + 540.0) % 360.0 - 180.0
  val latRad = atan(sinh(PI * (1.0 - 2.0 * (worldY / n))))
  val lat = Math.toDegrees(latRad).coerceIn(-85.0511, 85.0511)
  return lat to lng
}
