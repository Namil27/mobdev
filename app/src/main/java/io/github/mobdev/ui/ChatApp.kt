package io.github.mobdev.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.mobdev.ChatScreen
import io.github.mobdev.ChatUiState
import io.github.mobdev.ChatViewModel
import io.github.mobdev.R
import io.github.mobdev.data.ChatChannel
import io.github.mobdev.data.ChatMessage

@Composable
fun ChatApp(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding(),
        color = MaterialTheme.colorScheme.surface
    ) {
        when {
            state.screen == ChatScreen.Login -> LoginScreen(state, viewModel)
            state.screen == ChatScreen.Image -> ImageScreen(state.fullImageUrl, viewModel::handleBack)
            isLandscape -> LandscapeChatScreen(state, viewModel)
            state.screen == ChatScreen.Messages -> MessagesScreen(state, viewModel, showBack = true)
            else -> ChatsScreen(state, viewModel)
        }

        state.error?.let { message ->
            AlertDialog(
                onDismissRequest = viewModel::clearError,
                title = { Text(stringResource(R.string.error)) },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = viewModel::clearError) {
                        Text(stringResource(R.string.ok))
                    }
                }
            )
        }
    }
}

@Composable
private fun LoginScreen(state: ChatUiState, viewModel: ChatViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.login_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedTextField(
                value = state.login,
                onValueChange = viewModel::setLogin,
                label = { Text(stringResource(R.string.login)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = viewModel::setPassword,
                label = { Text(stringResource(R.string.password)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            Button(
                onClick = viewModel::signIn,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            ) {
                Text(stringResource(R.string.sign_in))
            }
            Loading(state.isLoading)
        }
    }
}

@Composable
private fun LandscapeChatScreen(state: ChatUiState, viewModel: ChatViewModel) {
    Row(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .width(320.dp)
                .fillMaxHeight()
        ) {
            ChatsScreen(state, viewModel)
        }
        VerticalDivider(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
        )
        if (state.selectedChannelId == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.choose_chat),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        } else {
            MessagesScreen(state, viewModel, showBack = false)
        }
    }
}

@Composable
private fun ChatsScreen(state: ChatUiState, viewModel: ChatViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = stringResource(R.string.chats),
            action = {
                TextButton(onClick = viewModel::signOut) {
                    Text(stringResource(R.string.sign_out))
                }
            }
        )
        if (state.channels.isEmpty() && !state.isLoading) {
            EmptyText(
                text = stringResource(R.string.empty_chats),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(state.channels, key = { it.id }) { channel ->
                    ChannelRow(
                        channel = channel,
                        selected = channel.id == state.selectedChannelId,
                        onClick = { viewModel.openChat(channel) }
                    )
                }
            }
        }
        Loading(state.isLoading)
    }
}

@Composable
private fun ChannelRow(channel: ChatChannel, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    ListItem(
        headlineContent = {
            Text(
                text = channel.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun MessagesScreen(
    state: ChatUiState,
    viewModel: ChatViewModel,
    showBack: Boolean
) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = state.selectedChannel?.title.orEmpty(),
            navigation = if (showBack) {
                {
                    TextButton(onClick = { viewModel.handleBack() }) {
                        Text(stringResource(R.string.back_to_chats))
                    }
                }
            } else {
                null
            }
        )
        if (state.selectedMessages.isEmpty() && !state.isLoading) {
            EmptyText(
                text = stringResource(R.string.empty_messages),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                reverseLayout = false,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FilledTonalButton(
                        onClick = viewModel::loadMoreMessages,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isLoading
                    ) {
                        Text(stringResource(R.string.load_more))
                    }
                }
                items(state.selectedMessages, key = { it.id }) { message ->
                    MessageRow(message, viewModel::openImage)
                }
            }
        }
        MessageInput(
            text = state.draft,
            onTextChange = viewModel::setDraft,
            onSend = viewModel::sendMessage,
            enabled = !state.isLoading && state.isOnline
        )
        Loading(state.isLoading)
    }
}

@Composable
private fun MessageRow(message: ChatMessage, onImageClick: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = message.author,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            message.createdAt?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        message.text?.let { Text(it) }
        message.thumbUrl?.let { thumb ->
            AsyncImage(
                model = thumb,
                contentDescription = stringResource(R.string.image),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 180.dp, height = 120.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        message.imageUrl?.let(onImageClick)
                    }
            )
        }
    }
}

@Composable
private fun MessageInput(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.message)) },
            maxLines = 4,
            enabled = enabled
        )
        Button(
            onClick = onSend,
            enabled = enabled && text.isNotBlank()
        ) {
            Text(stringResource(R.string.send))
        }
    }
}

@Composable
private fun ImageScreen(url: String?, onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim)
    ) {
        AsyncImage(
            model = url,
            contentDescription = stringResource(R.string.image),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        TextButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .background(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp)
                )
        ) {
            Text(stringResource(R.string.close))
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    navigation: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        navigation?.invoke()
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        action?.invoke()
    }
}

@Composable
private fun EmptyText(text: String, modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Loading(isLoading: Boolean) {
    if (isLoading) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.loading),
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }
}
