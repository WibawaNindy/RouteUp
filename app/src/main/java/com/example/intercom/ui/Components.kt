package com.example.intercom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intercom.R
import com.example.intercom.ui.theme.*

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg)) {
        Column(Modifier.padding(16.dp), content = content)
    }

@Composable
fun Avatar(name: String, size: Int = 48) = Box(
    Modifier.size(size.dp).background(Accent, CircleShape), contentAlignment = Alignment.Center
) { Text(name.take(1).uppercase(), color = Bg, fontWeight = FontWeight.Bold, fontSize = (size / 2.4).sp) }

@Composable
fun StatusDot(ok: Boolean) = Box(Modifier.size(10.dp).background(if (ok) OkGreen else Pink, CircleShape))

@Composable
fun RoadUpLogo(height: Dp = 37.dp) = Image(
    painterResource(R.drawable.routeup_logo), contentDescription = "RoadUp",
    modifier = Modifier.height(height).aspectRatio(240f / 218f),
)

@Composable
fun RoadUpWordmark(size: TextUnit) = Text(
    buildAnnotatedString {
        withStyle(SpanStyle(color = TextP)) { append("Road") }
        withStyle(SpanStyle(color = Accent)) { append("Up") }
    }, fontSize = size, fontWeight = FontWeight.Bold,
)

/** Latar layar + lingkaran dekor seperti di desain. */
@Composable
fun ScreenBackdrop(
    circle: Color = Bg2, cx: Dp = 106.dp, cy: Dp = 70.dp, r: Dp = 233.dp,
    content: @Composable BoxScope.() -> Unit,
) = Box(
    Modifier.fillMaxSize().background(Bg).drawBehind { drawCircle(circle, r.toPx(), Offset(cx.toPx(), cy.toPx())) },
    content = content,
)

/** Tombol bulat 56dp (>= 48dp) dengan label di bawahnya. */
@Composable
fun RoundAction(icon: ImageVector, label: String, onClick: () -> Unit, active: Boolean = false) =
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick, modifier = Modifier.size(56.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (active) Accent else CardBg, contentColor = if (active) Bg else TextP),
        ) { Icon(icon, contentDescription = label) }
        Spacer(Modifier.height(6.dp))
        Text(label, color = TextS, fontSize = 12.sp, maxLines = 1)
    }

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled, shape = RoundedCornerShape(50),
    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg,
        disabledContainerColor = CardBg, disabledContentColor = TextS),
) { Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp) }

@Composable
fun SecondaryButton(
    text: String, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit,
) = Button(
    onClick, modifier.heightIn(min = 56.dp).border(1.5.dp, if (enabled) Track else CardBg, RoundedCornerShape(16.dp)),
    enabled = enabled, shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(containerColor = CardBg, contentColor = Accent,
        disabledContainerColor = CardBg, disabledContentColor = Muted2),
) { Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }

@Composable
fun appSliderColors() = SliderDefaults.colors(
    thumbColor = Color.White, activeTrackColor = Accent, inactiveTrackColor = Track,
    disabledThumbColor = Muted2, disabledActiveTrackColor = Muted2, disabledInactiveTrackColor = Track,
)

/** Bilah bawah: Beranda, tombol GO, Suara. GO = mulai panggilan, atau kembali ke sesi yang sedang jalan. */
@Composable
fun BottomBar(onHome: () -> Unit, onGo: () -> Unit, onSound: () -> Unit, goEnabled: Boolean, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).height(92.dp)) {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).background(Pill, RoundedCornerShape(50)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onHome), contentAlignment = Alignment.Center) {
                Text("Beranda", color = Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.width(84.dp))
            Box(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onSound), contentAlignment = Alignment.Center) {
                Text("Suara", color = TextS, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).size(68.dp)
                .background(if (goEnabled) Accent else CardBg, CircleShape)
                .semantics { contentDescription = "Mulai atau lanjutkan panggilan" }
                .clickable(enabled = goEnabled, onClick = onGo),
            contentAlignment = Alignment.Center,
        ) { Text("GO", color = if (goEnabled) Bg else Muted2, fontWeight = FontWeight.Bold, fontSize = 26.sp) }
    }
