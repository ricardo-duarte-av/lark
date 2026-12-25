package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.AppContainer
import pt.aguiarvieira.lark.data.api.ApiException
import pt.aguiarvieira.lark.data.api.AuthChallenge
import pt.aguiarvieira.lark.data.api.Credentials
import pt.aguiarvieira.lark.data.api.DefaultInstance
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.data.api.checkInstance
import pt.aguiarvieira.lark.ui.LocalNavigator
import pt.aguiarvieira.lark.ui.components.CredentialFields
import pt.aguiarvieira.lark.ui.components.ErrorText
import pt.aguiarvieira.lark.ui.components.errorText

private const val NitterUrl = "https://github.com/ricardo-duarte-av/nitter"

/** An instance being typed, which is only saved after it passes a test. */
private class InstanceForm(
    addressState: MutableState<String>,
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val onSaved: () -> Unit,
) {
    var address by addressState
        private set
    var username by mutableStateOf("")
    val password = TextFieldState()
    var needsLogin by mutableStateOf(false)
        private set
    var testing by mutableStateOf(false)
        private set
    var error by mutableStateOf<ApiException?>(null)
        private set

    val url: HttpUrl? get() = InstanceUrl.parse(address)
    val complete: Boolean
        get() = url != null && (!needsLogin || username.isNotEmpty() && password.text.isNotEmpty())

    fun changeAddress(value: String) {
        address = value
        error = null
        // a login is only meant for the instance that asked for it
        needsLogin = false
        password.clearText()
    }

    fun save() {
        val url = url
        if (url == null || !complete || testing) return
        val typed = if (needsLogin) Credentials(username, password.text.toString()) else null
        testing = true
        error = null
        scope.launch {
            try {
                checkInstance(container.httpClient, url, typed ?: container.authGate.credentials(url))
                if (typed != null) container.authGate.submit(AuthChallenge(url, realm = null, rejected = false), typed)
                container.settingsStore.update { it.copy(instance = url.toString()) }
                onSaved()
            } catch (e: ApiException.AuthRequired) {
                // the first time there was nothing wrong yet
                if (needsLogin) error = e
                needsLogin = true
            } catch (e: ApiException) {
                error = e
            } finally {
                testing = false
            }
        }
    }
}

@Composable
fun InstanceDialog(container: AppContainer, current: HttpUrl, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val address = rememberSaveable { mutableStateOf(current.toString()) }
    val form = remember { InstanceForm(address, container, scope, onDismiss) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
        title = { Text(stringResource(R.string.settings_instance)) },
        text = { InstanceFields(form) },
        confirmButton = {
            Button(onClick = form::save, shapes = ButtonDefaults.shapes(), enabled = form.complete && !form.testing) {
                if (form.testing) LoadingIndicator() else Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun InstanceFields(form: InstanceForm) {
    val navigator = LocalNavigator.current
    val url = form.url
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_instance_requirement))
        TextButton(onClick = { navigator.openInBrowser(NitterUrl) }) {
            Text(stringResource(R.string.settings_instance_learn_more))
        }
        OutlinedTextField(
            value = form.address,
            onValueChange = form::changeAddress,
            modifier = Modifier.fillMaxWidth(),
            enabled = !form.testing,
            label = { Text(stringResource(R.string.settings_instance_url)) },
            singleLine = true,
            isError = url == null || form.error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { form.save() }),
        )
        when {
            url == null -> ErrorText(stringResource(R.string.settings_instance_invalid))
            !url.isHttps && form.needsLogin -> ErrorText(stringResource(R.string.auth_insecure))
            !url.isHttps -> ErrorText(stringResource(R.string.settings_instance_insecure))
        }
        if (form.needsLogin) {
            Text(stringResource(R.string.auth_text))
            val rejected = form.error is ApiException.AuthRequired
            CredentialFields(form.username, { form.username = it }, form.password, rejected, form::save)
        }
        if (form.testing) Text(stringResource(R.string.settings_instance_testing))
        form.error?.let { ErrorText(instanceErrorText(it)) }
        TextButton(onClick = { form.changeAddress(DefaultInstance) }, enabled = !form.testing) {
            Text(stringResource(R.string.settings_instance_reset))
        }
    }
}

@Composable
private fun instanceErrorText(error: ApiException): String = when (error) {
    is ApiException.Incompatible -> stringResource(R.string.settings_instance_incompatible)
    is ApiException.AuthRequired -> stringResource(R.string.auth_rejected)
    else -> errorText(error)
}
