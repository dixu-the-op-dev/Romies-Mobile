package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChartBar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class Solid3DModelType(val id: String, val label: String) {
  SPHERE_GLOBE("sphere_globe", "3D Globe"),
  CUBE_BOX("cube_box", "3D Cube"),
  PYRAMID_PRISM("pyramid_prism", "3D Pyramid"),
  ATOM_ORBITAL("atom_orbital", "3D Orbital"),
  DNA_HELIX("dna_helix", "3D Helix"),
  SOLAR_SYSTEM("solar_system", "3D Solar"),
  ROCKET_CONE("rocket_cone", "3D Rocket"),
  BAR_3D("bar_3d", "3D Chart");
}

fun resolveSolid3DModelType(rawShape: String?): Solid3DModelType? {
  val norm = rawShape?.trim()?.lowercase().orEmpty()
  if (norm.isBlank() || norm == "null" || norm == "none" || norm == "undefined" || norm == "n/a") {
    return null
  }
  return when {
    norm == "sphere_globe" || norm == "sphere" || norm == "globe" || norm == "planet" ||
      norm == "earth" || norm == "black_hole" || norm == "saturn" -> Solid3DModelType.SPHERE_GLOBE
    norm == "cube_box" || norm == "cube" || norm == "box" -> Solid3DModelType.CUBE_BOX
    norm == "pyramid_prism" || norm == "pyramid" || norm == "prism" || norm == "cone" ->
      Solid3DModelType.PYRAMID_PRISM
    norm == "atom_orbital" || norm == "atom" || norm == "orbital" || norm == "molecule" ->
      Solid3DModelType.ATOM_ORBITAL
    norm == "dna_helix" || norm == "dna" || norm == "helix" -> Solid3DModelType.DNA_HELIX
    norm == "solar_system" || norm == "solar" || norm == "planets" -> Solid3DModelType.SOLAR_SYSTEM
    norm == "rocket_cone" || norm == "rocket" -> Solid3DModelType.ROCKET_CONE
    norm == "bar_3d" || norm == "bars_3d" || norm == "chart_3d" -> Solid3DModelType.BAR_3D
    else -> null
  }
}

fun isSupported3dModel(rawShape: String?): Boolean = resolveSolid3DModelType(rawShape) != null

private data class Vec3(val x: Float, val y: Float, val z: Float) {
  operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
  operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
  operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
  fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
  fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
  fun normalized(): Vec3 {
    val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
    return Vec3(x / len, y / len, z / len)
  }
}

private data class RenderPrimitive(
  val depthZ: Float,
  val draw: DrawScope.() -> Unit,
)

private val MintBase = Color(0xFF2DD4BF)
private val CyanHighlight = Color(0xFF67E8F9)
private val EmeraldDeep = Color(0xFF065F46)
private val AmberWarm = Color(0xFFF59E0B)
private val SunGold = Color(0xFFFBBF24)
private val RoseAccent = Color(0xFFF472B6)
private val ComicInk = Color(0xFF0F172A)

@Composable
fun Solid3DModelCanvas(
  modelType: Solid3DModelType,
  rawShapeHint: String? = null,
  barsData: List<ChartBar> = emptyList(),
  sourceDomain: String? = null,
  onSourceClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var yaw by remember(modelType) { mutableFloatStateOf(0.55f) }
  var pitch by remember(modelType) { mutableFloatStateOf(0.32f) }
  var spinPhase by remember(modelType) { mutableFloatStateOf(0f) }
  var isUserDragging by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(modelType) {
    var lastFrame = 0L
    while (true) {
      withFrameMillis { ms ->
        if (lastFrame != 0L) {
          val dt = ((ms - lastFrame) / 1000f).coerceIn(0f, 0.05f)
          spinPhase += dt * 1.45f
          if (isUserDragging <= 0f) {
            yaw += dt * 0.55f
          } else {
            isUserDragging = (isUserDragging - dt).coerceAtLeast(0f)
          }
        }
        lastFrame = ms
      }
    }
  }

  val hasRing =
    rawShapeHint?.contains("black_hole", ignoreCase = true) == true ||
      rawShapeHint?.contains("saturn", ignoreCase = true) == true ||
      rawShapeHint?.contains("ring", ignoreCase = true) == true

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(164.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(
          Brush.radialGradient(
            colors = listOf(Color(0xFF152536), Color(0xFF0B121B)),
          )
        )
        .border(1.5.dp, MintBase.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        .testTag("solid_3d_canvas")
  ) {
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .pointerInput(modelType) {
            detectDragGestures { change, drag ->
              change.consume()
              isUserDragging = 1.6f
              yaw += drag.x * 0.011f
              pitch = (pitch + drag.y * 0.011f).coerceIn(-1.25f, 1.25f)
            }
          }
    ) {
      val primitives = mutableListOf<RenderPrimitive>()
      val scale = size.minDimension * 0.28f
      val cx = size.width / 2f
      val cy = size.height / 2f
      val lightDir = Vec3(-0.45f, -0.72f, 0.65f).normalized()

      fun rotate(v: Vec3): Vec3 {
        val x1 = v.x * cos(yaw) - v.z * sin(yaw)
        val z1 = v.x * sin(yaw) + v.z * cos(yaw)
        val y2 = v.y * cos(pitch) - z1 * sin(pitch)
        val z2 = v.y * sin(pitch) + z1 * cos(pitch)
        return Vec3(x1, y2, z2)
      }

      fun project(v: Vec3): Offset {
        val perspective = 3.8f / (3.8f - v.z).coerceAtLeast(1.1f)
        return Offset(cx + v.x * scale * perspective, cy + v.y * scale * perspective)
      }

      fun addQuad(
        p0: Vec3,
        p1: Vec3,
        p2: Vec3,
        p3: Vec3,
        baseColor: Color,
        cullBackface: Boolean = true,
        strokeWidth: Float = 1.8f,
      ) {
        val r0 = rotate(p0)
        val r1 = rotate(p1)
        val r2 = rotate(p2)
        val r3 = rotate(p3)
        val normal = (r1 - r0).cross(r2 - r0).normalized()
        if (cullBackface && normal.z <= -0.08f) return

        val diffuse = max(0f, normal.dot(lightDir))
        val specular = if (diffuse > 0.72f) ((diffuse - 0.72f) / 0.28f) * 0.48f else 0f
        val ambient = 0.28f
        val shaded =
          lerp(
            lerp(EmeraldDeep, baseColor, (ambient + diffuse * 0.72f).coerceIn(0f, 1f)),
            Color.White,
            specular.coerceIn(0f, 0.6f),
          )
        val avgZ = (r0.z + r1.z + r2.z + r3.z) / 4f
        val s0 = project(r0)
        val s1 = project(r1)
        val s2 = project(r2)
        val s3 = project(r3)
        primitives.add(
          RenderPrimitive(avgZ) {
            val path =
              Path().apply {
                moveTo(s0.x, s0.y)
                lineTo(s1.x, s1.y)
                lineTo(s2.x, s2.y)
                lineTo(s3.x, s3.y)
                close()
              }
            drawPath(path, shaded, style = Fill)
            if (strokeWidth > 0f) {
              drawPath(
                path,
                ComicInk,
                style = Stroke(width = strokeWidth, join = StrokeJoin.Round),
              )
            }
          }
        )
      }

      fun addTriangle(
        p0: Vec3,
        p1: Vec3,
        p2: Vec3,
        baseColor: Color,
        cullBackface: Boolean = true,
      ) {
        val r0 = rotate(p0)
        val r1 = rotate(p1)
        val r2 = rotate(p2)
        val normal = (r1 - r0).cross(r2 - r0).normalized()
        if (cullBackface && normal.z <= -0.05f) return

        val diffuse = max(0f, normal.dot(lightDir))
        val specular = if (diffuse > 0.75f) ((diffuse - 0.75f) / 0.25f) * 0.45f else 0f
        val shaded =
          lerp(
            lerp(EmeraldDeep, baseColor, (0.30f + diffuse * 0.70f).coerceIn(0f, 1f)),
            Color.White,
            specular,
          )
        val avgZ = (r0.z + r1.z + r2.z) / 3f
        val s0 = project(r0)
        val s1 = project(r1)
        val s2 = project(r2)
        primitives.add(
          RenderPrimitive(avgZ) {
            val path =
              Path().apply {
                moveTo(s0.x, s0.y)
                lineTo(s1.x, s1.y)
                lineTo(s2.x, s2.y)
                close()
              }
            drawPath(path, shaded, style = Fill)
            drawPath(path, ComicInk, style = Stroke(width = 2.0f, join = StrokeJoin.Round))
          }
        )
      }

      fun addShadedSphere(centerLocal: Vec3, radiusWorld: Float, color: Color) {
        val rc = rotate(centerLocal)
        val perspective = 3.8f / (3.8f - rc.z).coerceAtLeast(1.1f)
        val sc = Offset(cx + rc.x * scale * perspective, cy + rc.y * scale * perspective)
        val rPx = radiusWorld * scale * perspective
        primitives.add(
          RenderPrimitive(rc.z) {
            val highlightOffset = Offset(sc.x - rPx * 0.34f, sc.y - rPx * 0.34f)
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(Color.White, lerp(color, CyanHighlight, 0.35f), color, EmeraldDeep),
                  center = highlightOffset,
                  radius = (rPx * 1.45f).coerceAtLeast(2f),
                ),
              radius = rPx,
              center = sc,
            )
            drawCircle(
              color = ComicInk,
              radius = rPx,
              center = sc,
              style = Stroke(width = 2.0f),
            )
          }
        )
      }

      fun addSegment(aLocal: Vec3, bLocal: Vec3, color: Color, widthPx: Float = 3.2f) {
        val ra = rotate(aLocal)
        val rb = rotate(bLocal)
        val sa = project(ra)
        val sb = project(rb)
        primitives.add(
          RenderPrimitive((ra.z + rb.z) / 2f) {
            drawLine(ComicInk, sa, sb, strokeWidth = widthPx + 2.2f, cap = StrokeCap.Round)
            drawLine(color, sa, sb, strokeWidth = widthPx, cap = StrokeCap.Round)
          }
        )
      }

      fun addBox(cxB: Float, cyB: Float, czB: Float, hx: Float, hy: Float, hz: Float, colTop: Color, colSide: Color) {
        val v =
          arrayOf(
            Vec3(cxB - hx, cyB - hy, czB - hz),
            Vec3(cxB + hx, cyB - hy, czB - hz),
            Vec3(cxB + hx, cyB + hy, czB - hz),
            Vec3(cxB - hx, cyB + hy, czB - hz),
            Vec3(cxB - hx, cyB - hy, czB + hz),
            Vec3(cxB + hx, cyB - hy, czB + hz),
            Vec3(cxB + hx, cyB + hy, czB + hz),
            Vec3(cxB - hx, cyB + hy, czB + hz),
          )
        addQuad(v[0], v[3], v[2], v[1], colSide) // back
        addQuad(v[4], v[5], v[6], v[7], colSide) // front
        addQuad(v[0], v[1], v[5], v[4], colTop) // top
        addQuad(v[3], v[7], v[6], v[2], colSide) // bottom
        addQuad(v[1], v[2], v[6], v[5], colSide) // right
        addQuad(v[0], v[4], v[7], v[3], colSide) // left
      }

      when (modelType) {
        Solid3DModelType.CUBE_BOX -> {
          addBox(0f, 0f, 0f, 0.92f, 0.92f, 0.92f, CyanHighlight, MintBase)
        }
        Solid3DModelType.PYRAMID_PRISM -> {
          val apex = Vec3(0f, -1.05f, 0f)
          val b0 = Vec3(-0.95f, 0.88f, -0.95f)
          val b1 = Vec3(0.95f, 0.88f, -0.95f)
          val b2 = Vec3(0.95f, 0.88f, 0.95f)
          val b3 = Vec3(-0.95f, 0.88f, 0.95f)
          addQuad(b0, b1, b2, b3, EmeraldDeep, cullBackface = true)
          addTriangle(apex, b1, b0, MintBase)
          addTriangle(apex, b2, b1, CyanHighlight)
          addTriangle(apex, b3, b2, MintBase)
          addTriangle(apex, b0, b3, CyanHighlight)
        }
        Solid3DModelType.SPHERE_GLOBE -> {
          val latSteps = 8
          val lonSteps = 14
          val rad = if (hasRing) 0.78f else 1.04f
          fun spherePt(latIdx: Int, lonIdx: Int): Vec3 {
            val phi = (latIdx.toFloat() / latSteps) * PI.toFloat()
            val theta = (lonIdx.toFloat() / lonSteps) * (2f * PI.toFloat())
            return Vec3(
              rad * sin(phi) * cos(theta),
              -rad * cos(phi),
              rad * sin(phi) * sin(theta),
            )
          }
          for (i in 0 until latSteps) {
            for (j in 0 until lonSteps) {
              val p00 = spherePt(i, j)
              val p01 = spherePt(i, (j + 1) % lonSteps)
              val p11 = spherePt(i + 1, (j + 1) % lonSteps)
              val p10 = spherePt(i + 1, j)
              val bandColor =
                if (hasRing && rawShapeHint?.contains("black", ignoreCase = true) == true) {
                  Color(0xFF1E293B)
                } else if ((i + j) % 2 == 0) {
                  MintBase
                } else {
                  CyanHighlight
                }
              addQuad(p00, p01, p11, p10, bandColor, cullBackface = true, strokeWidth = 1.1f)
            }
          }
          if (hasRing) {
            val ringSegs = 28
            for (k in 0 until ringSegs) {
              val a0 = (k.toFloat() / ringSegs) * (2f * PI.toFloat())
              val a1 = ((k + 1).toFloat() / ringSegs) * (2f * PI.toFloat())
              val rIn = 1.02f
              val rOut = 1.46f
              addQuad(
                Vec3(cos(a0) * rIn, sin(a0) * 0.14f, sin(a0) * rIn),
                Vec3(cos(a0) * rOut, sin(a0) * 0.20f, sin(a0) * rOut),
                Vec3(cos(a1) * rOut, sin(a1) * 0.20f, sin(a1) * rOut),
                Vec3(cos(a1) * rIn, sin(a1) * 0.14f, sin(a1) * rIn),
                AmberWarm,
                cullBackface = false,
                strokeWidth = 0.8f,
              )
            }
          }
        }
        Solid3DModelType.ATOM_ORBITAL -> {
          addShadedSphere(Vec3(-0.10f, 0.06f, 0.05f), 0.22f, RoseAccent)
          addShadedSphere(Vec3(0.11f, -0.05f, -0.06f), 0.22f, CyanHighlight)
          addShadedSphere(Vec3(0f, 0f, 0.12f), 0.24f, MintBase)
          val tilts = listOf(0.55f, -0.55f, 1.50f)
          tilts.forEachIndexed { idx, tilt ->
            val segs = 24
            val orbitR = 1.24f
            for (s in 0 until segs) {
              val a0 = (s.toFloat() / segs) * 2f * PI.toFloat()
              val a1 = ((s + 1).toFloat() / segs) * 2f * PI.toFloat()
              fun orbitPt(a: Float): Vec3 {
                val x = cos(a) * orbitR
                val z = sin(a) * orbitR
                val yTilt = z * sin(tilt)
                val zTilt = z * cos(tilt)
                return Vec3(x, yTilt, zTilt)
              }
              addSegment(orbitPt(a0), orbitPt(a1), CyanHighlight.copy(alpha = 0.85f), widthPx = 2.0f)
            }
            val eAngle = spinPhase * (1.2f + idx * 0.25f) + idx * 2.1f
            val ex = cos(eAngle) * orbitR
            val ez = sin(eAngle) * orbitR
            addShadedSphere(Vec3(ex, ez * sin(tilt), ez * cos(tilt)), 0.13f, SunGold)
          }
        }
        Solid3DModelType.DNA_HELIX -> {
          val steps = 11
          val rad = 0.68f
          var prevA: Vec3? = null
          var prevB: Vec3? = null
          for (i in 0 until steps) {
            val y = -1.15f + (i.toFloat() / (steps - 1)) * 2.30f
            val angle = i * 0.68f + spinPhase * 0.9f
            val a = Vec3(cos(angle) * rad, y, sin(angle) * rad)
            val b = Vec3(cos(angle + PI.toFloat()) * rad, y, sin(angle + PI.toFloat()) * rad)
            addSegment(a, b, Color(0xFFE2E8F0), widthPx = 2.6f)
            addShadedSphere(a, 0.14f, MintBase)
            addShadedSphere(b, 0.14f, CyanHighlight)
            if (prevA != null && prevB != null) {
              addSegment(prevA, a, MintBase, widthPx = 3.0f)
              addSegment(prevB, b, CyanHighlight, widthPx = 3.0f)
            }
            prevA = a
            prevB = b
          }
        }
        Solid3DModelType.SOLAR_SYSTEM -> {
          addShadedSphere(Vec3(0f, 0f, 0f), 0.36f, SunGold)
          val orbits = listOf(0.62f to CyanHighlight, 0.95f to MintBase, 1.28f to RoseAccent)
          orbits.forEachIndexed { idx, (rOrbit, col) ->
            val segs = 22
            for (s in 0 until segs) {
              val a0 = (s.toFloat() / segs) * 2f * PI.toFloat()
              val a1 = ((s + 1).toFloat() / segs) * 2f * PI.toFloat()
              addSegment(
                Vec3(cos(a0) * rOrbit, 0f, sin(a0) * rOrbit),
                Vec3(cos(a1) * rOrbit, 0f, sin(a1) * rOrbit),
                Color.White.copy(alpha = 0.25f),
                widthPx = 1.4f,
              )
            }
            val ang = spinPhase * (1.4f - idx * 0.32f) + idx * 1.8f
            addShadedSphere(
              Vec3(cos(ang) * rOrbit, 0f, sin(ang) * rOrbit),
              0.12f + idx * 0.025f,
              col,
            )
          }
        }
        Solid3DModelType.ROCKET_CONE -> {
          // Conical nose + octagonal body + fins + exhaust
          val sides = 8
          val rBody = 0.42f
          val noseTip = Vec3(0f, -1.25f, 0f)
          for (s in 0 until sides) {
            val a0 = (s.toFloat() / sides) * 2f * PI.toFloat()
            val a1 = ((s + 1).toFloat() / sides) * 2f * PI.toFloat()
            val t0 = Vec3(cos(a0) * rBody, -0.45f, sin(a0) * rBody)
            val t1 = Vec3(cos(a1) * rBody, -0.45f, sin(a1) * rBody)
            val b0 = Vec3(cos(a0) * rBody, 0.72f, sin(a0) * rBody)
            val b1 = Vec3(cos(a1) * rBody, 0.72f, sin(a1) * rBody)
            addTriangle(noseTip, t1, t0, CyanHighlight)
            addQuad(t0, t1, b1, b0, Color(0xFFE2E8F0), cullBackface = true, strokeWidth = 1.3f)
          }
          // 3 bright Mint fins
          listOf(0f, 2.094f, 4.188f).forEach { finA ->
            val pInTop = Vec3(cos(finA) * rBody, 0.25f, sin(finA) * rBody)
            val pInBot = Vec3(cos(finA) * rBody, 0.78f, sin(finA) * rBody)
            val pOut = Vec3(cos(finA) * (rBody + 0.46f), 0.92f, sin(finA) * (rBody + 0.46f))
            addTriangle(pInTop, pOut, pInBot, MintBase, cullBackface = false)
          }
          addShadedSphere(Vec3(0f, 0.96f, 0f), 0.22f, AmberWarm)
        }
        Solid3DModelType.BAR_3D -> {
          val values =
            if (barsData.isNotEmpty()) barsData.take(5).map { it.value.coerceAtLeast(1f) }
            else listOf(35f, 72f, 54f, 92f)
          val maxVal = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
          val count = values.size
          val spacing = 0.56f
          val startX = -((count - 1) * spacing) / 2f
          val palette = listOf(CyanHighlight, MintBase, SunGold, RoseAccent, Color(0xFF60A5FA))
          values.forEachIndexed { idx, v ->
            val normH = (v / maxVal).coerceIn(0.18f, 1f) * 1.55f
            val x = startX + idx * spacing
            val topY = 0.85f - normH
            val midY = (topY + 0.85f) / 2f
            val col = palette[idx % palette.size]
            addBox(x, midY, 0f, 0.18f, normH / 2f, 0.18f, lerp(col, Color.White, 0.3f), col)
          }
        }
      }

      primitives.sortBy { it.depthZ }
      primitives.forEach { it.draw(this) }
    }

    Row(
      modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xD90A0F14),
        border = androidx.compose.foundation.BorderStroke(1.dp, MintBase.copy(alpha = 0.55f)),
      ) {
        Text(
          text = "${modelType.label} • Drag to orbit",
          color = Color(0xFFBAE6FD),
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
      if (!sourceDomain.isNullOrBlank()) {
        Surface(
          onClick = { onSourceClick?.invoke() },
          shape = RoundedCornerShape(999.dp),
          color = Color(0xD90F172A),
          border = androidx.compose.foundation.BorderStroke(1.dp, CyanHighlight.copy(alpha = 0.65f)),
        ) {
          Text(
            text = sourceDomain,
            color = CyanHighlight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
