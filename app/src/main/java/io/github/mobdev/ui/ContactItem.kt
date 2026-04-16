package io.github.mobdev.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mobdev.R
import io.github.mobdev.data.Contact

@Composable
fun ContactItem(contact: Contact) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = contact.name ?: "-")

            if (expanded) {
                Text(
                    text = "${stringResource(R.string.phone_label)}: ${contact.phoneNumber ?: "-"}",
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = "${stringResource(R.string.email_label)}: ${contact.email ?: "-"}",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}