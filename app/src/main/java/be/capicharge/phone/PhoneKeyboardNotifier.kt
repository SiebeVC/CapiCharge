package be.capicharge.phone

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import be.capicharge.R
import be.capicharge.appGraph
import be.capicharge.browser.TextInputBroker
import be.capicharge.browser.TextTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val CHANNEL_ID = "type_for_car"
private const val NOTIFICATION_ID = 4
private const val KEY_TEXT = "text"

/** What the phone shows for a target, e.g. "Email" or "Address or search". */
fun TextTarget.describe(): String = when (this) {
    is TextTarget.WebField -> label.ifBlank { "Text field" } + if (password) " (password)" else ""
    TextTarget.Address -> "Address or search"
    TextTarget.None -> "Not connected to the car"
}

/**
 * Lets you type on the phone whenever the car asks for text (P4.7): while a keyboard request is
 * open, the phone shows a "Type for the car" notification whose inline reply field opens the
 * phone keyboard. The reply goes through [TextInputBroker.send], like the car keyboard's text.
 */
class PhoneKeyboardNotifier(private val context: Context, private val broker: TextInputBroker) {

    private val notifications = NotificationManagerCompat.from(context)

    fun start(scope: CoroutineScope) {
        scope.launch { broker.request.collect { target -> if (target == null) cancel() else show(target) } }
    }

    @SuppressLint("MissingPermission") // checked with areNotificationsEnabled()
    private fun show(target: TextTarget) {
        if (!notifications.areNotificationsEnabled()) return
        createChannel()
        val reply = RemoteInput.Builder(KEY_TEXT).setLabel(target.describe()).build()
        val replyIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, TypeReplyReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE, // RemoteInput fills it in
        )
        val type = NotificationCompat.Action.Builder(R.drawable.ic_search, "Type", replyIntent)
            .addRemoteInput(reply)
            .setAllowGeneratedReplies(false)
            .build()
        val openApp = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_search)
            .setContentTitle("Type for the car")
            .setContentText(target.describe())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .addAction(type)
            .build()
        notifications.notify(NOTIFICATION_ID, notification)
    }

    private fun cancel() = notifications.cancel(NOTIFICATION_ID)

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Type for the car", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Shown when the car asks for text, so you can type it on the phone"
        channel.setSound(null, null)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

/** Receives the text typed into the notification's reply field. The text is never logged. */
class TypeReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_TEXT)?.toString()
        val broker = context.appGraph.textInput
        if (text == null || !broker.send(text)) {
            // Nothing to deliver to: close the notification instead of leaving it spinning.
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }
}
