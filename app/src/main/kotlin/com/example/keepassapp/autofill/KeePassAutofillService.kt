package com.example.keepassapp.autofill

import android.app.PendingIntent
import android.content.Intent
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillContext
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import com.example.keepassapp.R
import com.example.keepassapp.data.repository.DatabaseState
import com.example.keepassapp.data.repository.KeePassRepository
import com.example.keepassapp.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class KeePassAutofillService : AutofillService() {

    @Inject
    lateinit var repository: KeePassRepository

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        val context: List<FillContext> = request.fillContexts
        val structure = context.last().structure

        if (repository.state.value !is DatabaseState.Unlocked) {
            callback.onSuccess(buildUnlockResponse())
            return
        }

        val parser = AssistStructureParser(structure)
        if (!parser.hasLoginFields()) {
            callback.onSuccess(null)
            return
        }

        val packageName = structure.activityComponent?.packageName ?: ""
        val webDomain = parser.webDomain

        val entries = if (webDomain != null) {
            repository.findEntriesForDomain(webDomain)
        } else {
            repository.findEntriesForPackage(packageName)
        }

        if (entries.isEmpty()) {
            callback.onSuccess(null)
            return
        }

        val responseBuilder = FillResponse.Builder()
        entries.take(5).forEach { entry ->
            val datasetBuilder = Dataset.Builder()

            parser.usernameId?.let { id ->
                datasetBuilder.setValue(
                    id,
                    AutofillValue.forText(entry.username),
                    buildRemoteViews(entry.username),
                )
            }
            parser.passwordId?.let { id ->
                datasetBuilder.setValue(
                    id,
                    AutofillValue.forText(entry.password),
                    buildRemoteViews(entry.title),
                )
            }

            responseBuilder.addDataset(datasetBuilder.build())
        }

        callback.onSuccess(responseBuilder.build())
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        callback.onSuccess()
    }

    private fun buildUnlockResponse(): FillResponse {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val presentation = buildRemoteViews(getString(R.string.unlock_title))
        return FillResponse.Builder()
            .setAuthentication(emptyArray<AutofillId>(), pendingIntent.intentSender, presentation)
            .build()
    }

    private fun buildRemoteViews(text: String): RemoteViews =
        RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, text)
        }
}
