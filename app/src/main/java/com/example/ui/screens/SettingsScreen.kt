package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.MessDashboardData
import com.example.ui.components.CleanCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UpdateProfileDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.PrimaryCoralSoft
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.UpdateUrlValidator
import androidx.compose.ui.res.stringResource

@Composable
fun SettingsScreen(
    data: MessDashboardData,
    isBusy: Boolean,
    isCheckingUpdates: Boolean,
    onOpenMenu: () -> Unit,
    onUpdateProfile: (name: String, photoData: String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profile = data.userProfile
    val mess = data.mess
    val currentName = data.currentMember?.name ?: profile?.displayName ?: "Member"
    val currentPhoto = data.currentMember?.photoData ?: profile?.photoData.orEmpty()
    var showProfileDialog by remember { mutableStateOf(false) }
    var showUpdateApprovalDialog by remember { mutableStateOf(false) }
    var pendingApprovalPromptAfterCheck by remember { mutableStateOf(false) }

    val updateInfo = data.appUpdateInfo
    val installedCode = BuildConfig.VERSION_CODE.toLong()
    val installedName = BuildConfig.VERSION_NAME
    val hasUpdate = updateInfo != null &&
        updateInfo.latestVersionCode > installedCode &&
        UpdateUrlValidator.isAllowedApkUrl(updateInfo.updateUrl)

    val launchApprovedUpdate: (String) -> Unit = { url ->
        if (!UpdateUrlValidator.isAllowedApkUrl(url)) {
            onShowMessage("Blocked untrusted update link.")
        } else {
            val opened = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                context.startActivity(intent)
            }
            if (opened.isSuccess) {
                onShowMessage("Opening download link... Approve the Android installer prompt once download finishes.")
            } else {
                onShowMessage("Unable to open update download link.")
            }
        }
    }

    LaunchedEffect(isCheckingUpdates, hasUpdate, pendingApprovalPromptAfterCheck) {
        if (!isCheckingUpdates && pendingApprovalPromptAfterCheck) {
            pendingApprovalPromptAfterCheck = false
            if (hasUpdate) {
                showUpdateApprovalDialog = true
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("settings_menu_button")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.profile_mess_account_app_version),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Account & Profile Update Card
        item {
            SectionHeader(title = stringResource(R.string.account_profile))
            Spacer(modifier = Modifier.height(8.dp))
            CleanCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MemberAvatar(name = currentName, photoData = currentPhoto, size = 56.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(currentName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            if (!profile?.email.isNullOrBlank()) {
                                Text(profile.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (mess != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusPill(
                                    text = stringResource(R.string.text_4, mess.name, if (data.isAuthorizedManager) "Manager" else "Member"),
                                    containerColor = if (data.isAuthorizedManager) SecondarySlateSoft else PrimaryCoralSoft,
                                    contentColor = if (data.isAuthorizedManager) SecondarySlate else PrimaryCoral
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = OutlineSubtle)
                    Button(
                        onClick = { showProfileDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_update_profile_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SecondarySlate)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.update_name_profile_photo))
                    }
                }
            }
        }

        // App Version & Update Box
        item {
            SectionHeader(title = stringResource(R.string.app_version_updates))
            Spacer(modifier = Modifier.height(8.dp))
            CleanCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(stringResource(R.string.installed_version), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Text(
                                text = stringResource(R.string.v_build, installedName, installedCode),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                modifier = Modifier.testTag("settings_app_version_text")
                            )
                        }
                        if (!hasUpdate) {
                            StatusPill(
                                text = stringResource(R.string.up_to_date),
                                containerColor = SuccessSoft,
                                contentColor = SuccessEmerald
                            )
                        } else {
                            StatusPill(
                                text = stringResource(R.string.update_ready),
                                containerColor = PrimaryCoralSoft,
                                contentColor = PrimaryCoral
                            )
                        }
                    }

                    if (hasUpdate) {
                        val latestVersionLabel = updateInfo.latestVersionName.ifBlank {
                            "1.0.${updateInfo.latestVersionCode}"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showUpdateApprovalDialog = true }
                                .testTag("app_update_available_box"),
                            shape = RoundedCornerShape(14.dp),
                            color = PrimaryCoralSoft,
                            border = BorderStroke(1.5.dp, PrimaryCoral)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = stringResource(R.string.new_version_available),
                                        tint = PrimaryCoral,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.new_version_available_v_build, latestVersionLabel, updateInfo.latestVersionCode),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryCoral
                                        )
                                        if (updateInfo.releaseNotes.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = updateInfo.releaseNotes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = { showUpdateApprovalDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_download_install_update_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.download_install_update), color = NeutralWhite)
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NeutralCanvas
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.you_are_using_the_latest_version_of_messmate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            pendingApprovalPromptAfterCheck = true
                            onCheckForUpdates()
                        },
                        enabled = !isCheckingUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_updates_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = PrimaryCoral
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.checking_for_updates))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.check_for_updates),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.check_for_updates_2))
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Logout, contentDescription = null, tint = PrimaryCoral, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out), color = PrimaryCoral)
            }
        }
    }

    if (showUpdateApprovalDialog && hasUpdate) {
        val latestVersionLabel = updateInfo.latestVersionName.ifBlank {
            "1.0.${updateInfo.latestVersionCode}"
        }
        AlertDialog(
            onDismissRequest = { showUpdateApprovalDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = PrimaryCoral,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.update_available_v, latestVersionLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.installed_v_build_latest_v_build, installedName, installedCode, latestVersionLabel, updateInfo.latestVersionCode),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondarySlate
                    )
                    if (updateInfo.releaseNotes.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.what_s_new, updateInfo.releaseNotes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = stringResource(R.string.approve_to_automatically_download_the_new_update_and_launch_the_android_installer),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUpdateApprovalDialog = false
                        launchApprovedUpdate(updateInfo.updateUrl)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                    modifier = Modifier.testTag("approve_install_update_button")
                ) {
                    Text(stringResource(R.string.approve_install), color = NeutralWhite)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUpdateApprovalDialog = false },
                    modifier = Modifier.testTag("dismiss_update_dialog_button")
                ) {
                    Text(stringResource(R.string.later), color = SecondarySlate)
                }
            }
        )
    }

    if (showProfileDialog) {
        UpdateProfileDialog(
            currentName = currentName,
            currentPhotoData = currentPhoto,
            isBusy = isBusy,
            onDismiss = { showProfileDialog = false },
            onSave = { newName, newPhoto ->
                onUpdateProfile(newName, newPhoto)
                showProfileDialog = false
            }
        )
    }
}

