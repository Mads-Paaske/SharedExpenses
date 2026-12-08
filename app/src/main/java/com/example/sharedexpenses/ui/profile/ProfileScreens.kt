package com.example.sharedexpenses.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sharedexpenses.R
import com.example.sharedexpenses.data.local.UserEntity
import com.example.sharedexpenses.data.prefs.NotificationLevel
import com.example.sharedexpenses.data.repository.UserRepository
import com.example.sharedexpenses.ui.AppViewModelProvider
import com.example.sharedexpenses.domain.validateProfile
import com.example.sharedexpenses.ui.components.AppScreen
import com.example.sharedexpenses.ui.components.FormField
import com.example.sharedexpenses.ui.components.InfoCard
import com.example.sharedexpenses.ui.components.NavRow
import com.example.sharedexpenses.ui.components.PrimaryButton
import com.example.sharedexpenses.ui.components.RadioRow
import com.example.sharedexpenses.ui.components.SecondaryButton
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** F02 + F03. */
class ProfileViewModel(private val userRepository: UserRepository) : ViewModel() {
    val user: StateFlow<UserEntity?> = userRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val notificationLevel: StateFlow<NotificationLevel> = userRepository.notificationLevel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationLevel.ALL)

    fun updateProfile(name: String, phone: String, onDone: () -> Unit) {
        viewModelScope.launch {
            userRepository.updateProfile(name, phone)
            onDone()
        }
    }

    fun setNotificationLevel(level: NotificationLevel) {
        viewModelScope.launch { userRepository.setNotificationLevel(level) }
    }
}

/** Lo-fi 15 - My profile. */
@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit,
    onNotificationSettings: () -> Unit,
    onMyGroups: () -> Unit,
    onLogOut: () -> Unit,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val user by profileViewModel.user.collectAsStateWithLifecycle()
    AppScreen(title = stringResource(R.string.my_profile)) {
        user?.let {
            InfoCard(title = it.name) {
                Text(it.email)
                Text(it.phone)
            }
        }
        NavRow(stringResource(R.string.edit_profile), onEditProfile)
        NavRow(stringResource(R.string.notification_settings), onNotificationSettings)
        NavRow(stringResource(R.string.my_groups), onMyGroups)
        SecondaryButton(stringResource(R.string.log_out), onLogOut)
    }
}

/** Lo-fi 16 - Edit profile (F02). */
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val loaded by profileViewModel.user.collectAsStateWithLifecycle()
    val user = loaded ?: return
    var name by rememberSaveable { mutableStateOf(user.name) }
    var phone by rememberSaveable { mutableStateOf(user.phone) }

    val fieldErrors = validateProfile(name, user.email, phone)

    AppScreen(
        title = stringResource(R.string.edit_profile),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(
                stringResource(R.string.save_changes),
                { if (!fieldErrors.any) profileViewModel.updateProfile(name, phone, onBack) },
                enabled = !fieldErrors.any,
            )
        },
    ) {
        // Inline validation (S-16): errors show while typing, since the fields start filled in.
        FormField(name, { name = it }, stringResource(R.string.field_name),
            error = if (fieldErrors.name) stringResource(R.string.error_name) else null)
        // The email is the login (Firebase Authentication), so it is shown but not edited here.
        FormField(user.email, {}, stringResource(R.string.field_email), enabled = false)
        FormField(phone, { phone = it }, stringResource(R.string.field_phone),
            error = if (fieldErrors.phone) stringResource(R.string.error_phone) else null, keyboardType = KeyboardType.Phone)
    }
}

/** Lo-fi 17 / 30 / 31 - Notification settings (F03). */
@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val level by profileViewModel.notificationLevel.collectAsStateWithLifecycle()
    AppScreen(
        title = stringResource(R.string.notification_settings),
        onBack = onBack,
        bottomButton = { PrimaryButton(stringResource(R.string.done), onBack) },
    ) {
        Text(stringResource(R.string.choose_activity))
        Column(Modifier.selectableGroup()) {
            NotificationLevel.entries.forEach { option ->
                RadioRow(
                    text = when (option) {
                        NotificationLevel.ALL -> stringResource(R.string.notif_all)
                        NotificationLevel.MENTIONS -> stringResource(R.string.notif_mentions)
                        NotificationLevel.OFF -> stringResource(R.string.notif_off)
                    },
                    selected = level == option,
                    onClick = { profileViewModel.setNotificationLevel(option) },
                )
            }
        }
        Text(stringResource(R.string.notif_settings_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
