package com.mecres.security.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.telemetry.SupportRelay
import com.mecres.core.ui.ContactSupportForm
import com.mecres.core.ui.MyTicketsList
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.PrimaryChips
import com.mecres.core.ui.SupportController
import com.mecres.core.ui.SupportTexts
import com.mecres.core.ui.SwitchRow
import com.mecres.core.ui.TicketConversation
import com.mecres.security.resources.R

/** The app's one support state (draft, saved tickets, cooldown). */
@Composable
fun supportController(version: String): SupportController = SupportController.get(LocalContext.current, "security", version)

/** Contact support (prototype "contact"): sent to Mecres from inside the app. */
@Composable
fun ContactScreen(version: String) {
    val topics = listOf(R.string.contact_sa_t1, R.string.contact_sa_t2, R.string.contact_sa_t3, R.string.contact_sa_t4).map { stringResource(it) }
    var topic by rememberSaveable { mutableStateOf(-1) }
    var details by rememberSaveable { mutableStateOf(true) }
    ContactSupportForm(
        supportController(version), supportTexts(),
        button = { label, enabled, onClick, modifier -> PrimaryButton(label, onClick, modifier, enabled = enabled) },
        compose = { text ->
            ContactMessage.build(
                topics.getOrElse(topic) { topics.last() }, text, details,
                DeviceInfo(Build.VERSION.RELEASE, "${Build.MANUFACTURER} ${Build.MODEL}", version),
            )
        },
        header = {
            Text(stringResource(R.string.contact_sa_intro), color = MecresTheme.colors.sub)
            Text(stringResource(R.string.contact_sa_about), style = MaterialTheme.typography.titleSmall)
            PrimaryChips(topics, topic, { topic = it }, "topic")
        },
        extra = {
            SwitchRow(stringResource(R.string.contact_sa_include), stringResource(R.string.contact_sa_include_sub), details, { details = it }, Modifier.heightIn(min = 48.dp))
        },
    )
}

@Composable
fun TicketsScreen(version: String, onOpen: () -> Unit) {
    val controller = supportController(version)
    MyTicketsList(controller, supportTexts(), onOpen = { controller.open(it); onOpen() })
}

/** The ticket chosen in My tickets; its id stays out of the navigation route. */
@Composable
fun TicketScreen(version: String) {
    TicketConversation(supportController(version), supportTexts())
}

@Composable
fun supportTexts(): SupportTexts {
    // LocalResources follows a language change made in Settings; LocalContext's resources can stay on the old one.
    val res = androidx.compose.ui.platform.LocalResources.current
    return SupportTexts(
        messageLabel = stringResource(R.string.sup_describe_problem),
        emailLabel = stringResource(R.string.sup_reply_email),
        emailHint = stringResource(R.string.sup_email_hint),
        emailReason = stringResource(R.string.support_email_reason),
        privacyLine = stringResource(R.string.support_privacy_line),
        send = stringResource(R.string.sup_send_to_support),
        failed = stringResource(R.string.support_failed),
        loadFailed = stringResource(R.string.support_load_failed),
        sent = { res.getString(R.string.support_sent, it) },
        wait = { res.getString(R.string.support_wait, it) },
        problem = {
            res.getString(
                when (it) {
                    SupportRelay.Problem.EMPTY -> R.string.support_need_message
                    SupportRelay.Problem.TOO_LONG -> R.string.support_too_long
                    SupportRelay.Problem.NEED_EMAIL -> R.string.support_need_email
                    SupportRelay.Problem.BAD_EMAIL -> R.string.support_bad_email
                },
            )
        },
        number = { res.getString(R.string.support_number, it) },
        statusOpen = stringResource(R.string.support_open),
        statusWaiting = stringResource(R.string.support_waiting),
        statusResolved = stringResource(R.string.support_resolved),
        unread = stringResource(R.string.support_new),
        empty = stringResource(R.string.support_tickets_empty),
        clear = stringResource(R.string.support_clear),
        clearConfirm = stringResource(R.string.support_clear_confirm),
        cancel = stringResource(R.string.common_cancel),
        you = stringResource(R.string.support_you),
        sender = stringResource(R.string.support_sender),
        replyByEmail = stringResource(R.string.support_reply_by_email),
        loading = stringResource(R.string.support_loading),
    )
}
