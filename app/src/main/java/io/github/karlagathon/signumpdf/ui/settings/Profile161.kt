package io.github.karlagathon.signumpdf.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.MyData
import io.github.karlagathon.signumpdf.data.PersonalField
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.sign.CertStore
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.champagne

/*
 * 1.6.1 (owner 24.12.2026: "it looks unfinished, there is no Save"): Profile and My data with one large gold Save that is always seen,
 * fields in groups, and tiles of the same height.
 */

private val Round161 = RoundedCornerShape(20.dp)

/** the one gold button */
@Composable
internal fun Save161(enabled: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).clip(Round161).then(if (enabled) Modifier.champagne() else Modifier.background(Color(0xFF2A2A2E))).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .testTag(tag).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        val ink = if (enabled) Champagne.Ink else Color(0xFF9A9A9E)
        Icon(Icons.Outlined.Check, null, tint = ink, modifier = Modifier.size(25.dp))
        Text(stringResource(R.string.save), color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp))
    }
}

/** name of the field above, what was typed below; the whole place can be touched */
@Composable
internal fun Field161(label: String, value: String, onChange: (String) -> Unit, tag: String, modifier: Modifier = Modifier, icon: ImageVector? = null, keys: KeyboardType = KeyboardType.Text, own: Modifier = Modifier) {
    val c = LocalSignum.current; val focus = remember { FocusRequester() }; var on by remember { mutableStateOf(false) }
    Row(modifier.background(if (on) c.selectedFill else Color.Transparent).clickable(interactionSource = null, indication = null) { focus.requestFocus() }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, tint = c.accent, modifier = Modifier.padding(end = 13.dp).size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = c.text2, fontSize = 13.sp, lineHeight = 16.sp)
            BasicTextField(value, onChange, own.fillMaxWidth().heightIn(min = 26.dp).focusRequester(focus).onFocusChanged { on = it.isFocused }.semantics { contentDescription = label }.testTag(tag), singleLine = true,
                textStyle = TextStyle(color = c.text, fontSize = 17.sp), cursorBrush = SolidColor(c.accent), keyboardOptions = KeyboardOptions(keyboardType = keys))
        }
    }
}

@Composable
private fun Card161(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(modifier.fillMaxWidth().clip(Round161).background(c.surface).border(1.dp, c.cardOutline, Round161)) { content() }
}

@Composable
private fun Face161(photo: Bitmap?, edit: Boolean, size: Dp, onClick: () -> Unit) {
    val c = LocalSignum.current; val label = stringResource(R.string.profile_photo)
    Box(Modifier.size(size + 6.dp).then(if (edit) Modifier.clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick).testTag("profile_photo161") else Modifier)) {
        Box(Modifier.align(Alignment.Center).size(size).clip(CircleShape).background(c.surface).border(2.5.dp, Champagne.Line, CircleShape), contentAlignment = Alignment.Center) {
            if (photo != null) Image(photo.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon(Icons.Outlined.Person, null, tint = c.accent, modifier = Modifier.size(size * .56f)) }
        if (edit) Box(Modifier.align(Alignment.BottomEnd).size(40.dp).clip(CircleShape).background(c.background).padding(3.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PhotoCamera, null, tint = Champagne.Ink, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun Only161(modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    Row(modifier.padding(horizontal = 4.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, null, tint = c.accent, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.w161_only_here), color = c.text2, fontSize = 14.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 9.dp))
    }
}

@Composable
internal fun ProfileEdit161(name: String, onName: (String) -> Unit, email: String, onEmail: (String) -> Unit, photo: Bitmap?, emailOk: Boolean, canSave: Boolean, onPick: () -> Unit, onRemove: () -> Unit, onSave: () -> Unit) {
    val c = LocalSignum.current; val wide = LocalConfiguration.current.screenWidthDp >= 600; var ask by remember { mutableStateOf(false) }
    val face: @Composable () -> Unit = { Face161(photo, true, if (wide) 124.dp else 112.dp) { if (photo == null) onPick() else ask = true } }
    val fields: @Composable () -> Unit = {
        Card161 { Field161(stringResource(R.string.card_name), name, onName, "profile_name", Modifier.fillMaxWidth(), Icons.Outlined.Person) }
        Card161(Modifier.padding(top = 10.dp)) { Field161(stringResource(R.string.card_email), email, onEmail, "profile_email", Modifier.fillMaxWidth(), Icons.Outlined.Email, KeyboardType.Email) }
        if (!emailOk) Text(stringResource(R.string.profile_email_invalid), color = c.error, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp, top = 6.dp))
    }
    if (wide) Row(Modifier.fillMaxWidth().widthIn(max = 860.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(Modifier.width(200.dp), horizontalAlignment = Alignment.CenterHorizontally) { face(); Only161() }
        Column(Modifier.weight(1f)) { fields(); Save161(canSave, "profile_save", Modifier.padding(top = 14.dp), onSave) }
    } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        face(); Box(Modifier.height(14.dp)); fields(); Only161(Modifier.fillMaxWidth()); Save161(canSave, "profile_save", onClick = onSave)
    }
    if (ask) SignumDialog(stringResource(R.string.profile_photo), { ask = false }, dismissLabel = stringResource(R.string.cancel)) {
        SButton(stringResource(R.string.replace_image), { ask = false; onPick() }, Modifier.fillMaxWidth().testTag("photo_change161"))
        SButton(stringResource(R.string.profile_photo_remove), { ask = false; onRemove() }, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("photo_remove161"))
    }
}

@Composable
internal fun ProfileCard161(photo: Bitmap?, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = LocalSignum.current; val gone = stringResource(R.string.profile_delete); val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().testTag("profile_card161"), horizontalAlignment = Alignment.CenterHorizontally) {
        Face161(photo, false, 112.dp) { }
        Text(Prefs.profileName.ifBlank { "—" }, color = c.text, fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        if (Prefs.profileEmail.isNotBlank()) Text(Prefs.profileEmail, color = c.text2, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.heightIn(min = 48.dp).clip(shape).background(c.selectedFill).border(1.5.dp, c.accent, shape).clickable(role = Role.Button, onClick = onEdit).testTag("profile_edit161").padding(horizontal = 26.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(io.github.karlagathon.signumpdf.ui.components.Icons153.Pen, null, tint = c.accent, modifier = Modifier.size(21.dp)); Text(stringResource(R.string.profile_edit), color = c.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp)) }
            Box(Modifier.size(48.dp).clip(shape).border(1.dp, c.cardOutline, shape).clickable(role = Role.Button, onClick = onDelete).semantics { contentDescription = gone }, contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Delete, null, tint = c.text2, modifier = Modifier.size(22.dp)) }
        }
    }
}

/** signatures, my data, certificates: the same height, a touch opens them */
@Composable
internal fun Tiles161() {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(top = 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        @Composable fun tile(icon: ImageVector, n: Int, label: Int, tag: String, go: () -> Unit) = Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp).clip(Round161).background(c.surface).border(1.dp, c.cardOutline, Round161).clickable(role = Role.Button, onClick = go)
            .testTag(tag).padding(horizontal = 4.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(25.dp)); Text("$n", color = c.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(label), color = c.text2, fontSize = 13.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.fillMaxWidth())
        }
        tile(Icons.Outlined.Draw, SignatureVault.items.size, R.string.bk_signatures, "tile_signatures161") { App.go(Screen.Signatures) }
        tile(Icons.Outlined.Badge, MyData.items.size, R.string.w161_data, "tile_data161") { App.go(Screen.MyData) }
        tile(Icons.Outlined.VerifiedUser, CertStore.items.size, R.string.bk_certs, "tile_certs161") { App.go(Screen.ProfileSection(R.string.certs)) }
    }
}

/** Pure (tested): the groups of My data, two short fields beside each other */
internal enum class Group161(val label: Int, val icon: ImageVector, val rows: List<List<PersonalField>>) {
    PERSON(R.string.w161_person, Icons.Outlined.Person, listOf(listOf(PersonalField.FIRST_NAME, PersonalField.LAST_NAME), listOf(PersonalField.BIRTH_DATE, PersonalField.BIRTH_PLACE))),
    ADDRESS(R.string.w161_address, Icons.Outlined.Home, listOf(listOf(PersonalField.STREET, PersonalField.HOUSE_NUMBER), listOf(PersonalField.POSTAL_CODE, PersonalField.CITY), listOf(PersonalField.COUNTRY))),
    CONTACT(R.string.w161_contact, Icons.Outlined.Phone, listOf(listOf(PersonalField.PHONE), listOf(PersonalField.EMAIL))),
    VEHICLE(R.string.w161_vehicle, Icons.Outlined.DirectionsCar, listOf(listOf(PersonalField.VEHICLE)));
    val fields get() = rows.flatten()
}

@Composable
internal fun DataGroups161(values: Map<PersonalField, String>, own: @Composable () -> Modifier, onChange: (PersonalField, String) -> Unit) {
    val conf = LocalConfiguration.current; val wide = conf.screenWidthDp >= 600; val large = conf.fontScale > 1.25f
    val c = LocalSignum.current
    @Composable fun group(g: Group161, modifier: Modifier) = Column(modifier) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(g.icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
            Text(stringResource(g.label), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 9.dp))
            Text(stringResource(R.string.w161_x_of_y, g.fields.count { !values[it].isNullOrBlank() }, g.fields.size), color = c.accent, fontSize = 14.sp)
        }
        Card161 {
            val rows = if (large) g.fields.map { listOf(it) } else g.rows
            rows.forEachIndexed { n, row ->
                if (n > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.separator))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) { row.forEachIndexed { k, f ->
                    if (k > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.separator))
                    // a street needs more room than its number, a town more than its code
                    val share = when (f) { PersonalField.HOUSE_NUMBER, PersonalField.POSTAL_CODE -> .75f; PersonalField.STREET, PersonalField.CITY -> 1.25f; else -> 1f }
                    Field161(stringResource(f.label), values[f].orEmpty(), { onChange(f, it) }, "pd_" + f.key, Modifier.weight(share).fillMaxHeight(), keys = when (f) { PersonalField.PHONE -> KeyboardType.Phone; PersonalField.EMAIL -> KeyboardType.Email; else -> KeyboardType.Text }, own = own())
                } }
            }
        }
    }
    if (wide) Group161.entries.chunked(2).forEach { two -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) { two.forEach { group(it, Modifier.weight(1f)) } } }
    else Group161.entries.forEach { group(it, Modifier.fillMaxWidth()) }
}
