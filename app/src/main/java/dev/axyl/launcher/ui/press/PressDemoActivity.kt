package dev.axyl.launcher.ui.press

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Standalone demo of the press-and-hold interaction, independent of the Axyl Home screen.
 * Launch with:
 *   adb shell am start -n dev.axyl.launcher/.ui.press.PressDemoActivity
 * (append `.debug` to the package when testing a debug build).
 *
 * It owns its own [PressSheetController] and uses the same [Modifier.pressAndHold],
 * [PressActionSheetHost], [pressDepth], [PressDepthEffects] and [PressLaunch] helpers as the
 * launcher. Tapping a row launches [PressDemoTargetActivity] with ActivityOptions clip-reveal
 * from the row bounds; holding opens the staggered action sheet, and holding through the rise
 * lets the same finger slide onto a row to highlight and release to run it.
 */
class PressDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.rgb(10, 15, 36)))
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PressDemoScreen()
            }
        }
    }
}

private data class DemoApp(
    val id: String,
    val label: String,
    val glyph: PressGlyph,
    val tint: Color,
)

private val demoApps = listOf(
    DemoApp("notes", "Field Notes", PressGlyph.Pencil, Color(0xFF8FB4FF)),
    DemoApp("music", "Night Radio", PressGlyph.Link, Color(0xFFB7A4FF)),
    DemoApp("files", "Archive", PressGlyph.Folder, Color(0xFF9BE1D0)),
    DemoApp("gallery", "Shutter", PressGlyph.Star, Color(0xFFFFC7A1)),
    DemoApp("settings", "Control", PressGlyph.Gear, Color(0xFFA9B6FF)),
    DemoApp("clock", "Alarms", PressGlyph.Info, Color(0xFFF4B8D0)),
)

@Composable
private fun PressDemoScreen() {
    val controller = remember { PressSheetController() }
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current

    fun launchFromRow(app: DemoApp, anchor: PressAnchor) {
        val intent = Intent(context, PressDemoTargetActivity::class.java)
            .putExtra(PressDemoTargetActivity.EXTRA_LABEL, app.label)
        PressLaunch.startIntentFromAnchor(context, intent, anchor)
    }

    fun openSheetFor(app: DemoApp) {
        val opened = controller.openSheet(
            PressSheetSession(
                title = app.label,
                icon = null,
                initial = PressSheetSession.initialOf(app.label),
                primaryActions = listOf(
                    PressAction(PressActionIds.EditFavorites, "Edit Favorites", PressGlyph.Star),
                    PressAction(PressActionIds.AddToFolder, "Add to Folder", PressGlyph.Folder),
                    PressAction(PressActionIds.Uninstall, "Uninstall", PressGlyph.Trash),
                    PressAction(PressActionIds.More, "More", PressGlyph.More, expandable = true),
                ),
                moreActions = listOf(
                    PressAction(PressActionIds.Rename, "Rename", PressGlyph.Pencil),
                    PressAction(PressActionIds.AppInfo, "App Info", PressGlyph.Info),
                    PressAction(PressActionIds.Hide, "Hide", PressGlyph.EyeOff),
                ),
                secondaryActions = listOf(
                    PressAction(PressActionIds.HomeSettings, "Home Screen Settings", PressGlyph.Gear),
                ),
                onAction = { id ->
                    val message = when (id) {
                        PressActionIds.EditFavorites -> "Edit Favorites"
                        PressActionIds.AddToFolder -> "Add to Folder"
                        PressActionIds.Uninstall -> "Uninstall ${app.label}"
                        PressActionIds.Rename -> "Rename ${app.label}"
                        PressActionIds.AppInfo -> "App Info for ${app.label}"
                        PressActionIds.Hide -> "Hide ${app.label}"
                        PressActionIds.HomeSettings -> "Home Screen Settings"
                        else -> id
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                onRename = {
                    Toast.makeText(context, "Rename ${app.label}", Toast.LENGTH_SHORT).show()
                },
                onInfo = {
                    Toast.makeText(context, "App Info for ${app.label}", Toast.LENGTH_SHORT).show()
                },
            ),
        )
        if (!opened) {
            Toast.makeText(context, "Press unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        Box(Modifier.fillMaxSize()) {
        // Backdrop that scales to 0.96 and blurs up to 20 dp as the sheet rises.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pressDepth(controller.depthProgress, reducedMotion)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF142044), Color(0xFF0A0F24), Color(0xFF070A18)),
                    ),
                ),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 36.dp, end = 12.dp)
                    .size(260.dp)
                    .clip(RoundedCornerShape(130.dp))
                    .background(Color(0xFF233B78).copy(alpha = 0.45f)),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Press & Hold Lab",
                    color = Color(0xFFF4F6FF),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tap to launch with a row clip-reveal. Hold 400 ms for the action sheet, " +
                        "then keep the finger down and slide onto an action to highlight it.",
                    color = Color(0xFFB8C2E6),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(18.dp))
                demoApps.forEach { app ->
                    DemoRow(
                        app = app,
                        controller = controller,
                        onTap = { anchor -> launchFromRow(app, anchor) },
                        onHold = { openSheetFor(app) },
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Pill: 50 × 254 dp at 44 dp inset · bloom from touch x · hold 120→400 ms",
                    color = Color(0xFF8A96BE),
                    fontSize = 12.sp,
                )
            }
        }

        PressDepthEffects(
            active = controller.session != null,
            reducedMotion = reducedMotion,
        )
            PressActionSheetHost(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun DemoRow(
    app: DemoApp,
    controller: PressSheetController,
    onTap: (PressAnchor) -> Unit,
    onHold: () -> Unit,
) {
    val pressState = rememberPressRowState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .pressAndHold(
                key = app.id,
                controller = controller,
                onTap = onTap,
                onLongPress = { onHold() },
                state = pressState,
                onClickLabel = "Open ${app.label}",
                onLongClickLabel = "Options for ${app.label}",
            )
            .semantics { contentDescription = app.label }
            .padding(start = 56.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        val s = pressState.iconScale
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(app.tint)
                    .semantics { contentDescription = "${app.label} icon" },
                contentAlignment = Alignment.Center,
            ) {
                PressGlyphIcon(
                    glyph = app.glyph,
                    modifier = Modifier.size(26.dp),
                    color = Color(0xFF0A1030),
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = app.label,
                color = Color(0xFFF3F5FF),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(210.dp),
            )
        }
    }
}

/** Destination opened by a demo row tap so ActivityOptions transitions can be observed. */
class PressDemoTargetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.rgb(14, 22, 48)))
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "Demo app"
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                BackHandler { finish() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0E1630))
                        .systemBarsPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Launched from row",
                            color = Color(0xFF9FB0FF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = label,
                            color = Color(0xFFF5F7FF),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "ActivityOptions.makeClipRevealAnimation anchored to the row bounds",
                            color = Color(0xFFB8C2E6),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { finish() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PressMotionSpec.ActionIconBackground,
                                contentColor = PressMotionSpec.ActionIconGlyph,
                            ),
                        ) {
                            Text("Back to demo", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_LABEL = "dev.axyl.launcher.press.demo.label"
    }
}
