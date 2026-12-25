package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.ApiException

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.loading)
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        ContainedLoadingIndicator(Modifier.semantics { contentDescription = description })
    }
}

@Composable
fun MessageState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(96.dp),
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
            }
        }
        if (title != null) {
            Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Button(onClick = onAction, shapes = ButtonDefaults.shapes()) { Text(action) }
        }
    }
}

@Composable
fun ErrorState(error: ApiException, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val icon = when (error) {
        is ApiException.Network -> Icons.Rounded.CloudOff
        is ApiException.AuthRequired -> Icons.Rounded.Lock
        is ApiException.RateLimited -> Icons.Rounded.HourglassEmpty
        is ApiException.Rejected -> Icons.Rounded.SearchOff
        is ApiException.Incompatible, is ApiException.Server -> Icons.Rounded.ErrorOutline
    }
    val action = when (error) {
        // asking the instance again also brings back the login dialog
        is ApiException.AuthRequired -> stringResource(R.string.sign_in)
        is ApiException.Rejected -> null
        else -> stringResource(R.string.retry)
    }
    MessageState(icon, errorText(error), modifier, action = action, onAction = onRetry)
}

@Composable
fun errorText(error: ApiException): String = when (error) {
    is ApiException.Network -> stringResource(R.string.error_network)
    is ApiException.AuthRequired -> stringResource(R.string.error_auth)
    is ApiException.RateLimited -> stringResource(R.string.error_rate_limited)
    is ApiException.Incompatible -> stringResource(R.string.error_incompatible)
    is ApiException.Server -> stringResource(R.string.error_server, error.status)
    is ApiException.Rejected -> when {
        error.code == "user_suspended" -> stringResource(R.string.error_suspended)
        error.code.endsWith("_not_found") -> stringResource(R.string.error_not_found)
        else -> error.message
    }
}
