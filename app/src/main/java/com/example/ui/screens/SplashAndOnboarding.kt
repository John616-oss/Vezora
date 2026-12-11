package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.strings.AppStrings
import com.example.ui.theme.LocalVezoraColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    tagline: String,
    onFinished: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "splashAlpha"
    )

    val vezoraColors = LocalVezoraColors.current
    val bgPrimary = MaterialTheme.colorScheme.background
    val bgSecondary = MaterialTheme.colorScheme.surface

    LaunchedEffect(Unit) {
        visible = true
        delay(1450L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(bgPrimary, bgSecondary, bgPrimary))
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(32.dp)
                .scale(scale)
                .alpha(alpha)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_vezora_launcher_fg),
                contentDescription = "VEZORA Crest Logo",
                modifier = Modifier
                    .size(136.dp)
                    .clip(RoundedCornerShape(32.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "VEZORA",
                style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 6.sp),
                color = vezoraColors.goldPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tagline,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(140.dp)
                    .height(3.dp)
                    .clip(CircleShape),
                color = vezoraColors.goldPrimary,
                trackColor = vezoraColors.goldSecondary.copy(alpha = 0.2f)
            )
        }
    }
}

private data class OnboardingSlide(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
fun OnboardingScreen(
    strings: AppStrings,
    onComplete: () -> Unit
) {
    val slides = remember {
        listOf(
            OnboardingSlide(
                title = "Smart Budget Management",
                subtitle = "Plan monthly, weekly, and category spending limits with proactive 50%, 80%, and 100% alerts.",
                icon = Icons.Default.PieChart
            ),
            OnboardingSlide(
                title = "Effortless Peso Tracking",
                subtitle = "Record income, expenses, and transfers across Cash, GCash, Maya, and Bank accounts with centavo accuracy.",
                icon = Icons.Default.AccountBalanceWallet
            ),
            OnboardingSlide(
                title = "Savings Goals & Challenges",
                subtitle = "Build your Emergency Fund, gadget goals, or 30-Day & 52-Week Peso challenges with real progress tracking.",
                icon = Icons.Default.Savings
            ),
            OnboardingSlide(
                title = "Clear Financial Reports",
                subtitle = "Analyze cash flow, net worth, bills, and debts offline—with zero required fees or subscriptions.",
                icon = Icons.Default.Insights
            )
        )
    }

    val vezoraColors = LocalVezoraColors.current
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VEZORA",
                    style = MaterialTheme.typography.titleLarge,
                    color = vezoraColors.goldPrimary,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Image(
                painter = painterResource(id = R.drawable.img_wealth_hero),
                contentDescription = "VEZORA Wealth Illustration",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.height(16.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val slide = slides[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = vezoraColors.goldPrimary.copy(alpha = 0.14f),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = slide.icon,
                                contentDescription = slide.title,
                                tint = vezoraColors.goldPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = slide.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) vezoraColors.goldPrimary else MaterialTheme.colorScheme.outline)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (pagerState.currentPage < slides.lastIndex) {
                GoldPrimaryButton(
                    text = "Next",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                )
            } else {
                GoldPrimaryButton(
                    text = strings.getStartedFree,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_start_button"),
                    onClick = onComplete
                )
            }
        }
    }
}
