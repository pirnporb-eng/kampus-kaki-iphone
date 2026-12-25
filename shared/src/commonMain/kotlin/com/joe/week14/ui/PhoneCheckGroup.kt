package com.joe.week14.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.joe.week14.reminders.MAX_PLANNED
import com.joe.week14.reminders.PhoneProblem

/** The "Will reminders ring?" part of Settings: each problem has a button to the right phone page. */
@Composable
fun PhoneCheckGroup(problems: List<PhoneProblem>, onFix: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (problems.isEmpty()) {
        Text("Yes. Nothing on this phone is blocking them.", fontWeight = FontWeight.Bold)
    }
    for (problem in problems) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(problem.text, Modifier.weight(1f))
            TextButton(onClick = onFix) { Text("Fix") }
        }
    }
    Text(
        "The iPhone keeps the next $MAX_PLANNED reminders. Open Kampus Kaki every few days so new ones are added. " +
            "Also check that Silent Mode and Focus are off.",
        color = colors.onSurfaceVariant,
    )
    Text(
        "Watch: an Apple Watch shows reminders by itself. For another watch, turn on Kampus Kaki in the " +
            "Notifications list of its phone app, such as Huawei Health.",
        color = colors.onSurfaceVariant,
    )
}
