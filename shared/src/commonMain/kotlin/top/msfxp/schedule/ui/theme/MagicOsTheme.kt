package top.msfxp.schedule.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme

// 荣耀 MagicOS 风格的基础圆角与间距
object MagicOsTokens {
    val CardCorner = 24.dp
    val HeroCorner = 28.dp
    val PillCorner = 22.dp
}

// 晨雾蓝配色：浅色模式使用雾白画布与纯白卡片，强调色取自荣耀蓝
fun magicOsLightColorScheme(): Colors = lightColorScheme(
    primary = Color(0xFF2C65F5),
    onPrimary = Color.White,
    primaryVariant = Color(0xFF5D8BFF),
    onPrimaryVariant = Color(0xFFDCE8FF),
    error = Color(0xFFE5484D),
    onError = Color.White,
    errorContainer = Color(0xFFFFF0F0),
    onErrorContainer = Color(0xFF8E1B20),
    disabledPrimary = Color(0xFFBFD2FF),
    disabledOnPrimary = Color(0xFFF7FAFF),
    disabledPrimaryButton = Color(0xFFBFD2FF),
    disabledOnPrimaryButton = Color.White,
    disabledPrimarySlider = Color(0xFFB6CAF4),
    primaryContainer = Color(0xFFE8F0FF),
    onPrimaryContainer = Color(0xFF1C4FD8),
    secondary = Color(0xFFE8EEF8),
    onSecondary = Color(0xFF1B2435),
    secondaryVariant = Color(0xFFF1F5FB),
    onSecondaryVariant = Color(0xFF253047),
    disabledSecondary = Color(0xFFF3F5F9),
    disabledOnSecondary = Color.White,
    disabledSecondaryVariant = Color(0xFFEEF1F6),
    disabledOnSecondaryVariant = Color(0xFFAAB3C2),
    secondaryContainer = Color(0xFFEEF3FA),
    onSecondaryContainer = Color(0xFF7C8AA0),
    secondaryContainerVariant = Color(0xFFE9EFF8),
    onSecondaryContainerVariant = Color(0xFF7C8AA0),
    tertiaryContainer = Color(0xFFEEF0FF),
    onTertiaryContainer = Color(0xFF4A5ADF),
    tertiaryContainerVariant = Color(0xFFE9EDFF),
    background = Color(0xFFF2F5FA),
    onBackground = Color(0xFF151B2B),
    onBackgroundVariant = Color(0xFF7A869B),
    surface = Color(0xFFF2F5FA),
    onSurface = Color(0xFF141A29),
    surfaceVariant = Color(0xFFF1F5FB),
    onSurfaceSecondary = Color(0xFF354155),
    onSurfaceVariantSummary = Color(0xFF758196),
    onSurfaceVariantActions = Color(0xFFA2ABBA),
    disabledOnSurface = Color(0xFFB6BFCC),
    surfaceContainer = Color.White,
    onSurfaceContainer = Color(0xFF141A29),
    onSurfaceContainerVariant = Color(0xFF758196),
    surfaceContainerHigh = Color(0xFFE7EDF7),
    onSurfaceContainerHigh = Color(0xFF657187),
    surfaceContainerHighest = Color(0xFFDCE5F2),
    onSurfaceContainerHighest = Color(0xFF141A29),
    outline = Color(0xFFD7E0EC),
    dividerLine = Color(0xFFE8EDF5),
    windowDimming = Color(0x52101928),
    sliderKeyPoint = Color(0x66A6B9D9),
    sliderKeyPointForeground = Color(0xFF4E82FF),
    sliderBackground = Color(0x140D1B33)
)

// 深空蓝配色：低亮度墨蓝画布搭配柔和的发光蓝强调色
fun magicOsDarkColorScheme(): Colors = darkColorScheme(
    primary = Color(0xFF7CA6FF),
    onPrimary = Color(0xFF081B3E),
    primaryVariant = Color(0xFF4B7DE8),
    onPrimaryVariant = Color(0xFFD5E2FF),
    error = Color(0xFFFF7B7B),
    onError = Color(0xFF3B0707),
    errorContainer = Color(0xFF361418),
    onErrorContainer = Color(0xFFFFDAD6),
    disabledPrimary = Color(0xFF2B3D62),
    disabledOnPrimary = Color(0xFF7385A4),
    disabledPrimaryButton = Color(0xFF2B3D62),
    disabledOnPrimaryButton = Color(0xFF8FA2C3),
    disabledPrimarySlider = Color(0xFF3E5276),
    primaryContainer = Color(0xFF233B67),
    onPrimaryContainer = Color(0xFFA9C6FF),
    secondary = Color(0xFF263246),
    onSecondary = Color(0xFFEAF0FF),
    secondaryVariant = Color(0xFF1B2536),
    onSecondaryVariant = Color(0xFFDCE5F5),
    disabledSecondary = Color(0xFF1E2838),
    disabledOnSecondary = Color(0xFF63718A),
    disabledSecondaryVariant = Color(0xFF1D2737),
    disabledOnSecondaryVariant = Color(0xFF6B7890),
    secondaryContainer = Color(0xFF1B2536),
    onSecondaryContainer = Color(0xFF8190A8),
    secondaryContainerVariant = Color(0xFF202B3F),
    onSecondaryContainerVariant = Color(0xFF8190A8),
    tertiaryContainer = Color(0xFF222B4E),
    onTertiaryContainer = Color(0xFF9EB2FF),
    tertiaryContainerVariant = Color(0xFF252D45),
    background = Color(0xFF0B1019),
    onBackground = Color(0xFFECF1FB),
    onBackgroundVariant = Color(0xFF8B98AE),
    surface = Color(0xFF0B1019),
    onSurface = Color(0xFFEEF3FD),
    surfaceVariant = Color(0xFF192334),
    onSurfaceSecondary = Color(0xFFC9D3E4),
    onSurfaceVariantSummary = Color(0xFF8996AC),
    onSurfaceVariantActions = Color(0xFF66758C),
    disabledOnSurface = Color(0xFF566278),
    surfaceContainer = Color(0xFF121A28),
    onSurfaceContainer = Color(0xFFECF1FB),
    onSurfaceContainerVariant = Color(0xFF8C99AE),
    surfaceContainerHigh = Color(0xFF1C2738),
    onSurfaceContainerHigh = Color(0xFF9AA7BC),
    surfaceContainerHighest = Color(0xFF253247),
    onSurfaceContainerHighest = Color(0xFFECF1FB),
    outline = Color(0xFF2B394D),
    dividerLine = Color(0xFF202C3E),
    windowDimming = Color(0x99000000),
    sliderKeyPoint = Color(0x667A8AA6),
    sliderKeyPointForeground = Color(0xFF8AB1FF),
    sliderBackground = Color(0x24FFFFFF)
)

// 暮光紫配色：沿用同一套 MagicOS 层级，替换为紫霞强调色与暖雾底色
fun magicOsDuskLightColorScheme(): Colors = magicOsLightColorScheme().copy(
    primary = Color(0xFF7C5CE6),
    primaryVariant = Color(0xFFA18BFF),
    onPrimaryVariant = Color(0xFFEFE9FF),
    primaryContainer = Color(0xFFEFE8FF),
    onPrimaryContainer = Color(0xFF4E34B4),
    tertiaryContainer = Color(0xFFFFF0F5),
    onTertiaryContainer = Color(0xFFA63D6E),
    secondary = Color(0xFFEFE8FA),
    onSecondary = Color(0xFF271D3A),
    secondaryVariant = Color(0xFFF5F0FB),
    onSecondaryVariant = Color(0xFF2E233D),
    secondaryContainer = Color(0xFFF2ECFB),
    onSecondaryContainer = Color(0xFF827492),
    tertiaryContainerVariant = Color(0xFFF9EDF8),
    background = Color(0xFFF6F3FA),
    onBackground = Color(0xFF1D1728),
    onBackgroundVariant = Color(0xFF857A96),
    surface = Color(0xFFF6F3FA),
    onSurface = Color(0xFF1B1626),
    surfaceVariant = Color(0xFFF4EFFA),
    onSurfaceSecondary = Color(0xFF40364F),
    onSurfaceVariantSummary = Color(0xFF827492),
    onSurfaceVariantActions = Color(0xFFB1A4C1),
    disabledOnSurface = Color(0xFFBFB5CB),
    onSurfaceContainer = Color(0xFF1B1626),
    onSurfaceContainerVariant = Color(0xFF827492),
    surfaceContainerHigh = Color(0xFFEDE6F6),
    onSurfaceContainerHigh = Color(0xFF716586),
    surfaceContainerHighest = Color(0xFFE3D9F1),
    onSurfaceContainerHighest = Color(0xFF1B1626),
    outline = Color(0xFFDFD5EB),
    dividerLine = Color(0xFFEDE6F4),
    windowDimming = Color(0x52180F28),
    sliderKeyPoint = Color(0x66B7A6D1),
    sliderKeyPointForeground = Color(0xFF997DFF),
    sliderBackground = Color(0x14140D26)
)

fun magicOsDuskDarkColorScheme(): Colors = magicOsDarkColorScheme().copy(
    primary = Color(0xFFB7A3FF),
    onPrimary = Color(0xFF241657),
    primaryVariant = Color(0xFF8A72EF),
    onPrimaryVariant = Color(0xFFE2D9FF),
    primaryContainer = Color(0xFF35286A),
    onPrimaryContainer = Color(0xFFD9CEFF),
    tertiaryContainer = Color(0xFF3D2337),
    onTertiaryContainer = Color(0xFFFFB0D5),
    secondary = Color(0xFF332A4D),
    onSecondary = Color(0xFFEFE8FF),
    secondaryVariant = Color(0xFF211A31),
    onSecondaryVariant = Color(0xFFE5DCF6),
    secondaryContainer = Color(0xFF211930),
    onSecondaryContainer = Color(0xFF9487AE),
    secondaryContainerVariant = Color(0xFF2A203D),
    onSecondaryContainerVariant = Color(0xFF9487AE),
    background = Color(0xFF0F0C18),
    onBackground = Color(0xFFF3EEFF),
    onBackgroundVariant = Color(0xFF9B90B2),
    surface = Color(0xFF0F0C18),
    onSurface = Color(0xFFF5F0FF),
    surfaceVariant = Color(0xFF1D172B),
    onSurfaceSecondary = Color(0xFFD3C9E5),
    onSurfaceVariantSummary = Color(0xFF978BAF),
    onSurfaceVariantActions = Color(0xFF766A8D),
    disabledOnSurface = Color(0xFF62576F),
    surfaceContainer = Color(0xFF161121),
    onSurfaceContainer = Color(0xFFF3EEFF),
    onSurfaceContainerVariant = Color(0xFF978BAF),
    surfaceContainerHigh = Color(0xFF241C35),
    onSurfaceContainerHigh = Color(0xFFA598BC),
    surfaceContainerHighest = Color(0xFF302544),
    onSurfaceContainerHighest = Color(0xFFF3EEFF),
    outline = Color(0xFF3D3151),
    dividerLine = Color(0xFF2B223D),
    sliderKeyPoint = Color(0xFF668E7DB8),
    sliderKeyPointForeground = Color(0xFFA892FF),
    sliderBackground = Color(0x24FFFFFF)
)

// 使用圆润字形与紧凑字距建立 MagicOS 的大标题层级
fun magicOsTextStyles(): TextStyles = defaultTextStyles(
    main = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    paragraph = TextStyle(fontSize = 16.sp, lineHeight = 25.sp, letterSpacing = 0.1.sp),
    body1 = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    body2 = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    button = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
    footnote1 = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    footnote2 = TextStyle(fontSize = 11.sp, lineHeight = 16.sp),
    headline1 = TextStyle(fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    headline2 = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    subtitle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    title1 = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    title2 = TextStyle(fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    title3 = TextStyle(fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    title4 = TextStyle(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp)
)

@Composable
fun isMagicOsDark(): Boolean = MiuixTheme.colorScheme.background.luminance() < 0.5f

// 雾蓝到浅紫的灵动渐变画布，为所有页面提供统一的通透底色
@Composable
fun Modifier.magicOsBackground(): Modifier {
    val scheme = MiuixTheme.colorScheme
    val dark = isMagicOsDark()
    val top = scheme.primary.copy(alpha = if (dark) 0.12f else 0.10f).compositeOver(scheme.background)
    val bottom = scheme.primary.copy(alpha = if (dark) 0.02f else 0.03f).compositeOver(scheme.background)
    val primaryGlow = scheme.primary.copy(alpha = if (dark) 0.10f else 0.11f)
    val secondaryGlow = scheme.primaryVariant.copy(alpha = if (dark) 0.07f else 0.09f)
    return drawBehind {
        drawRect(Brush.verticalGradient(listOf(top, scheme.background, bottom)))
        drawCircle(primaryGlow, radius = size.width * 0.78f, center = Offset(size.width * 0.94f, -size.height * 0.02f))
        drawCircle(secondaryGlow, radius = size.width * 0.64f, center = Offset(size.width * 0.02f, size.height * 0.32f))
    }
}

// 纯白或墨蓝卡片外沿的柔和轮廓
@Composable
fun Modifier.magicOsCardSurface(cornerRadius: Dp = MagicOsTokens.CardCorner): Modifier {
    val outline = MiuixTheme.colorScheme.outline.copy(alpha = if (isMagicOsDark()) 0.62f else 0.52f)
    return this
        .squircleClip(cornerRadius)
        .squircleBorder(width = 0.75.dp, color = outline, cornerRadius = cornerRadius)
}

// 课程卡片在浅色模式下使用低饱和粉彩底色，透过原课程色保持辨识度
@Composable
fun magicOsCourseCardBackground(baseColor: Color, strength: Float = 1f): Color {
    val dark = isMagicOsDark()
    val tint = if (dark) 0.30f else 0.16f
    return baseColor.copy(alpha = (tint * strength).coerceIn(0.06f, 0.42f))
        .compositeOver(MiuixTheme.colorScheme.surfaceContainer)
}

// 顶部洞察卡片的蓝紫云霞渐变
@Composable
fun magicOsInsightBrush(): Brush {
    val scheme = MiuixTheme.colorScheme
    return if (isMagicOsDark()) {
        Brush.linearGradient(
            listOf(
                scheme.primary.copy(alpha = 0.24f).compositeOver(scheme.surfaceContainerHigh),
                scheme.surfaceContainerHigh,
                scheme.primaryVariant.copy(alpha = 0.16f).compositeOver(scheme.surfaceContainerHigh)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                scheme.primary.copy(alpha = 0.11f).compositeOver(scheme.surfaceContainer),
                scheme.primary.copy(alpha = 0.05f).compositeOver(scheme.surfaceContainer),
                scheme.primaryVariant.copy(alpha = 0.08f).compositeOver(scheme.surfaceContainer)
            )
        )
    }
}

// 账号英雄卡片的高饱和荣耀蓝渐变
@Composable
fun magicOsHeroBrush(): Brush {
    val scheme = MiuixTheme.colorScheme
    val base = if (isMagicOsDark()) Color(0xFF0D1024) else Color(0xFF11162E)
    return Brush.linearGradient(
        listOf(
            scheme.primary.copy(alpha = 0.72f).compositeOver(base),
            scheme.primary.copy(alpha = 0.86f).compositeOver(base),
            scheme.primaryVariant.copy(alpha = 0.72f).compositeOver(base)
        )
    )
}

// 设置页分组标题：左侧短胶囊加文字，减少传统列表的厚重感
@Composable
fun MagicOsSectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .padding(start = 8.dp, top = 4.dp)
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(14.dp)
                .background(
                    brush = Brush.verticalGradient(
                        listOf(MiuixTheme.colorScheme.primary, Color(0xFF7D8CFF))
                    ),
                    shape = RoundedCornerShape(2.dp)
                )
        )
        Text(
            text = text,
            style = MagicOsTypography.section,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

private object MagicOsTypography {
    val section = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
}
