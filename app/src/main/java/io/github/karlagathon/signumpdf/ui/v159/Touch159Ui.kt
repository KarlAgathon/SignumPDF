package io.github.karlagathon.signumpdf.ui.v159

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Touch159
import io.github.karlagathon.signumpdf.pdf.Touch159.Kind
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.fit157

/** 1.5.9: hands a number, an address or a date to the phone's own app. SIGNUM only opens it; calling, sending and saving is done there. */
internal object Go159 {
    private fun open(i: Intent) { runCatching { App.activity!!.startActivity(i) }.onFailure { App.toast(App.str(R.string.d159_no_app)) } }
    fun dial(n: String) = open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", n, null)))
    fun sms(n: String) = open(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", n, null)))
    fun mail(a: String) = open(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", a, null)))
    fun web(u: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addCategory(Intent.CATEGORY_BROWSABLE))
    fun map(a: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(a))))
    fun contact(name: String?, phone: String?, mail: String?) = open(Intent(Intent.ACTION_INSERT).setType(ContactsContract.RawContacts.CONTENT_TYPE).apply {
        name?.let { putExtra(ContactsContract.Intents.Insert.NAME, it) }; phone?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }; mail?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) } })
    /** a whole day; the calendar app shows it first, nothing is entered by SIGNUM */
    fun calendar(day: String, title: String) {
        val (y, m, d) = day.split('-').map(String::toInt)
        val at = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d) }.timeInMillis
        open(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, at).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, at + 86_400_000L).putExtra(CalendarContract.Events.TITLE, title))
    }
    fun copy(t: String) {
        (App.appCtx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("SIGNUM", t))
        // 1.6.2: from Android 13 on the phone says it itself (it stood there twice)
        if (android.os.Build.VERSION.SDK_INT < 33) App.toast(App.str(R.string.d159_copied))
    }
    fun share(t: String) = open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null))
    /** "Friday, 15.01.2027" in the language of the app */
    fun dayName(day: String): String {
        val (y, m, d) = day.split('-').map(String::toInt); val l = App.activity?.resources?.configuration?.locales?.get(0) ?: java.util.Locale.getDefault()
        val c = java.util.GregorianCalendar(y, m - 1, d, 12, 0)
        return java.text.SimpleDateFormat("EEEE", l).format(c.time).replaceFirstChar { it.titlecase(l) } + ", " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, l).format(c.time)
    }
}

internal fun kindIcon159(k: Kind): ImageVector = when (k) {
    Kind.PHONE -> Icons.Outlined.Call; Kind.MAIL -> Icons.Outlined.Mail; Kind.WEB -> Icons.Outlined.Language
    Kind.DATE -> Icons.Outlined.Event; Kind.IBAN -> Icons.Outlined.AccountBalance; Kind.ADDRESS -> Icons.Outlined.Place
}

/** [title] = name of the document, offered as the name of the calendar entry */
@Composable
internal fun Touched159(f: Touch159.Found, title: String, onMark: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val low = fit157().low
    fun e(key: String, icon: ImageVector, label: String, main: Boolean = false, keep: Boolean = false, run: () -> Unit) = BarItem157(key, icon, label, main) { run(); if (!keep) onClose() }
    val copy = stringResource(R.string.sel_copy_short)
    val shown = if (f.kind == Kind.IBAN) f.use.chunked(4).joinToString(" ") else if (f.kind == Kind.DATE) Go159.dayName(f.use) else f.value
    val copyIt = e("copy", Icons.Outlined.ContentCopy, copy, f.kind == Kind.IBAN) { Go159.copy(if (f.kind == Kind.DATE) f.value else if (f.kind == Kind.IBAN) f.use else f.value) }
    val mark = e("mark", Icons.Outlined.TextFields, stringResource(R.string.d159_select), run = onMark)
    val share = e("share", Icons.Outlined.Share, stringResource(R.string.share)) { Go159.share(shown) }
    val items = when (f.kind) {
        Kind.PHONE -> listOf(e("call", Icons.Outlined.Call, stringResource(R.string.d159_call), true) { Go159.dial(f.use) }, e("sms", Icons.Outlined.Sms, stringResource(R.string.d159_message)) { Go159.sms(f.use) },
            e("contact", Icons.Outlined.PersonAdd, stringResource(R.string.d159_contact)) { Go159.contact(null, f.use, null) }, copyIt)
        Kind.MAIL -> listOf(e("mail", Icons.Outlined.Mail, stringResource(R.string.d159_write), true) { Go159.mail(f.use) }, e("contact", Icons.Outlined.PersonAdd, stringResource(R.string.d159_contact)) { Go159.contact(null, null, f.use) }, copyIt)
        Kind.WEB -> listOf(e("open", Icons.Outlined.OpenInNew, stringResource(R.string.open), true) { Go159.web(f.use) }, copyIt, mark)
        Kind.DATE -> listOf(e("calendar", Icons.Outlined.EventAvailable, stringResource(R.string.d159_calendar), true) { Go159.calendar(f.use, title) }, copyIt, mark)
        Kind.IBAN -> listOf(copyIt, share, mark)
        Kind.ADDRESS -> listOf(e("map", Icons.Outlined.Map, stringResource(R.string.d159_map), true) { Go159.map(f.use) }, copyIt, share)
    }
    val close = BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close), run = onClose)
    val name = stringResource(when (f.kind) { Kind.PHONE -> R.string.d159_phone; Kind.MAIL -> R.string.d159_mail; Kind.WEB -> R.string.d159_web; Kind.DATE -> R.string.d159_date; Kind.IBAN -> R.string.d159_iban; Kind.ADDRESS -> R.string.d159_address })
    @Composable fun words(m: Modifier) = Row(m.padding(horizontal = 12.dp, vertical = if (low) 6.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Seal159(kindIcon159(f.kind), if (low) 40.dp else 44.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(name, color = Color(0xFFC9C5BC), fontSize = 14.sp, maxLines = 1)
            Text(shown, color = Color.White, fontSize = if (shown.length > 27 || low) 16.sp else 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("touched159_value"))
        }
    }
    if (low) Bar159(items, close, "touched159", modifier.widthIn(max = 760.dp), lead = { words(Modifier.weight(2.4f)) })
    else Bar159(items, close, "touched159", modifier.widthIn(max = 520.dp), head = { words(Modifier.fillMaxWidth()) })
}
