package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.AuthChallenge
import pt.aguiarvieira.lark.data.api.Credentials

/** Asks for the HTTP authentication of an instance. */
@Composable
fun AuthDialog(challenge: AuthChallenge, onSubmit: (Credentials) -> Unit, onDismiss: () -> Unit) {
    var username by rememberSaveable { mutableStateOf("") }
    // not saveable, it shouldn't be written anywhere unencrypted
    var password by remember { mutableStateOf("") }
    val complete = username.isNotEmpty() && password.isNotEmpty()
    val submit = { if (complete) onSubmit(Credentials(username, password)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        title = { Text(stringResource(R.string.auth_title, challenge.instance.host)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.auth_text))
                if (!challenge.realm.isNullOrBlank()) Text(stringResource(R.string.auth_realm, challenge.realm))
                if (!challenge.instance.isHttps) ErrorText(stringResource(R.string.auth_insecure))
                if (challenge.rejected) ErrorText(stringResource(R.string.auth_rejected))
                OutlinedTextField(
                    value = username,
                    // it separates the username from the password, so it can't be part of it
                    onValueChange = { username = it.replace(":", "") },
                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
                    label = { Text(stringResource(R.string.username)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
                    label = { Text(stringResource(R.string.password)) },
                    singleLine = true,
                    isError = challenge.rejected,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            }
        },
        confirmButton = {
            Button(onClick = submit, shapes = ButtonDefaults.shapes(), enabled = complete) {
                Text(stringResource(R.string.sign_in))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}
