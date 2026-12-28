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
import androidx.annotation.StringRes
import dev.axyl.launcher.R
import dev.axyl.launcher.ui.axylString

/**
 * Standalone demo of the press-and-hold interaction, independent of the Axyl Home screen.
 * Launch with:
 *   adb shell am start -n dev.axyl.launcher/.ui.press.PressDemoActivity
 * (append `.debug` to the package when testing a debug build).
 *
 * It owns its own [PressSheetController] and uses the same [Modifier.pressAndHold],
 * [PressActionSheetHost], [pressDepth], [PressDepthEffects] and [PressLaunch] helpers as the
 * launcher. Tapping a row launches [PressDemoTargetActivity] with ActivityOptions clip-reveal
 * from the row bounds; holding opens the staggered action sheet, and the finger that opened
 * the sheet is consumed until lifted so it never selects a sheet action.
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
    @StringRes val labelRes: Int,
    val glyph: PressGlyph,
    val tint: Color,
)

private val demoApps = listOf(
    DemoApp("notes", R.string.press_demo_app_notes, PressGlyph.Pencil, Color(0xFF8FB4FF)),
    DemoApp("music", R.string.press_demo_app_music, PressGlyph.Link, Color(0xFFB7A4FF)),
    DemoApp("files", R.string.press_demo_app_files, PressGlyph.Folder, Color(0xFF9BE1D0)),
    DemoApp("gallery", R.string.press_demo_app_gallery, PressGlyph.Star, Color(0xFFFFC7A1)),
    DemoApp("settings", R.string.press_demo_app_settings, PressGlyph.Gear, Color(0xFFA9B6FF)),
    DemoApp("clock", R.string.press_demo_app_clock, PressGlyph.Info, Color(0xFFF4B8D0)),
)

@Composable
private fun PressDemoScreen() {
    val controller = remember { PressSheetController() }
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current

    fun launchFromRow(app: DemoApp, anchor: PressAnchor) {
        val intent = Intent(context, PressDemoTargetActivity::class.java)
            .putExtra(PressDemoTargetActivity.EXTRA_LABEL, context.getString(app.labelRes))
        PressLaunch.startIntentFromAnchor(context, intent, anchor)
    }

    fun openSheetFor(app: DemoApp) {
        val label = context.getString(app.labelRes)
        val opened = controller.openSheet(
            PressSheetSession(
                title = label,
                icon = null,
                initial = PressSheetSession.initialOf(label),
                primaryActions = listOf(
                    PressAction(PressActionIds.EditFavorites, context.getString(R.string.edit_home), PressGlyph.Star),
                    PressAction(PressActionIds.AddToFolder, context.getString(R.string.add_to_folder), PressGlyph.Folder),
                    PressAction(PressActionIds.Uninstall, context.getString(R.string.uninstall), PressGlyph.Trash),
                    PressAction(PressActionIds.More, context.getString(R.string.more), PressGlyph.More, expandable = true),
                ),
                moreActions = listOf(
                    PressAction(PressActionIds.Rename, context.getString(R.string.rename), PressGlyph.Pencil),
                    PressAction(PressActionIds.AppInfo, context.getString(R.string.app_info_title), PressGlyph.Info),
                    PressAction(PressActionIds.Hide, context.getString(R.string.hide), PressGlyph.EyeOff),
                ),
                secondaryActions = listOf(
                    PressAction(PressActionIds.HomeSettings, context.getString(R.string.home_screen_settings), PressGlyph.Gear),
                ),
                onAction = { id ->
                    val message = when (id) {
                        PressActionIds.EditFavorites -> context.getString(R.string.edit_home)
                        PressActionIds.AddToFolder -> context.getString(R.string.add_to_folder)
                        PressActionIds.Uninstall -> context.getString(R.string.press_demo_uninstall_label, label)
                        PressActionIds.Rename -> context.getString(R.string.press_demo_rename_label, label)
                        PressActionIds.AppInfo -> context.getString(R.string.press_demo_app_info_label, label)
                        PressActionIds.Hide -> context.getString(R.string.press_demo_hide_label, label)
                        PressActionIds.HomeSettings -> context.getString(R.string.home_screen_settings)
                        else -> id
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                onRename = {
                    Toast.makeText(context, context.getString(R.string.press_demo_rename_toast, label), Toast.LENGTH_SHORT).show()
                },
                onInfo = {
                    Toast.makeText(context, context.getString(R.string.press_demo_app_info_label, label), Toast.LENGTH_SHORT).show()
                },
            ),
        )
        if (!opened) {
            Toast.makeText(context, context.getString(R.string.press_demo_unavailable), Toast.LENGTH_SHORT).show()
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
                    text = axylString(R.string.press_demo_title),
                    color = Color(0xFFF4F6FF),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = axylString(R.string.press_demo_body),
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
                    text = axylString(R.string.press_demo_footer),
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
    val label = axylString(app.labelRes)
    val openLabel = axylString(R.string.press_demo_open, label)
    val optionsLabel = axylString(R.string.press_demo_options, label)
    val iconDescription = axylString(R.string.press_demo_icon, label)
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
                onClickLabel = openLabel,
                onLongClickLabel = optionsLabel,
            )
            .semantics { contentDescription = label }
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
                    .semantics { contentDescription = iconDescription },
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
                text = label,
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
        val label = intent.getStringExtra(EXTRA_LABEL) ?: getString(R.string.press_demo_default_app)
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
                            text = axylString(R.string.press_demo_launched),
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
                            text = axylString(R.string.press_demo_launched_body),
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
                            Text(axylString(R.string.press_demo_back), fontWeight = FontWeight.SemiBold)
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
