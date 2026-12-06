package fr.pepsfood.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun kitchenColors(dark: Boolean, sage: Boolean): ColorScheme {
    val ink = Color(0xff183c30)
    val cream = Color(0xfffffaf0)
    return if (dark)
        darkColorScheme(
            primary = if (sage) Color(0xffb7d7a3) else Color(0xffffb399),
            onPrimary = Color(0xff3f2019),
            primaryContainer = Color(0xff65372b),
            onPrimaryContainer = cream,
            secondary = Color(0xffc7dba8),
            secondaryContainer = Color(0xff344c38),
            onSecondaryContainer = Color(0xffe6f4ce),
            background = Color(0xff121e19),
            onBackground = cream,
            surface = Color(0xff1d2b24),
            onSurface = cream,
            surfaceContainer = Color(0xff25352b),
            surfaceVariant = Color(0xff304037),
            onSurfaceVariant = Color(0xffced7cb),
            outline = Color(0xff91a295),
            error = Color(0xffffb7aa),
        )
    else
        lightColorScheme(
            primary = if (sage) Color(0xff396449) else Color(0xff99402d),
            onPrimary = Color.White,
            primaryContainer = Color(0xfff9dfd0),
            onPrimaryContainer = Color(0xff562e22),
            secondary = ink,
            secondaryContainer = Color(0xffdce9c7),
            onSecondaryContainer = ink,
            background = Color(0xfff8f6ec),
            onBackground = ink,
            surface = cream,
            onSurface = ink,
            surfaceContainer = Color(0xffefeee2),
            surfaceVariant = Color(0xffe3e7d8),
            onSurfaceVariant = Color(0xff4a5d50),
            outline = Color(0xff718474),
            error = Color(0xff962d22),
        )
}

internal val kitchenTypography =
    Typography().let { t ->
        t.copy(
            headlineLarge =
                t.headlineLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 36.sp,
                    lineHeight = 41.sp,
                ),
            titleLarge =
                t.titleLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 25.sp,
                    lineHeight = 30.sp,
                ),
            titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
    }

@Composable
internal fun KitchenHero(title: String, detail: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xff183c30))) {
        Image(
            painterResource(R.drawable.cuisine),
            null,
            Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xf0183429), Color(0xda183429), Color(0x30183429))
                    )
                )
        )
        Column(
            Modifier.fillMaxWidth(.78f).padding(22.dp).heightIn(min = 100.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(6.dp))
            Text(detail, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun KitchenTile(
    title: String,
    detail: String,
    illustration: Int? = null,
    action: () -> Unit,
) {
    Surface(
        onClick = action,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (illustration != null) {
                FoodArt(illustration, Modifier.size(60.dp))
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.kitchen_next), null, Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun KitchenSection(
    title: String,
    initialOpen: Boolean = false,
    content: @Composable () -> Unit,
) {
    val open =
        androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(initialOpen)
        }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ open.value = !open.value }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(if (open.value) "−" else "+")
                }
            }
            if (open.value) content()
        }
    }
}
