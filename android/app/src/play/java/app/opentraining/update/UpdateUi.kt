package app.opentraining.update

import android.content.Context
import androidx.compose.runtime.Composable

// Play builds update through the Play Store: no updater, no network, nothing to show.

const val UPDATES_AVAILABLE = false

@Suppress("UNUSED_PARAMETER")
fun onAppStart(context: Context) {}

@Composable
fun UpdateCard() {}

@Composable
fun UpdateSettings() {}
