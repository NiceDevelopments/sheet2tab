package com.nicedevelopments.vomblatt.pro

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.nicedevelopments.vomblatt.ui.stringResource
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.nicedevelopments.vomblatt.BuildConfig
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.VomBlattApp
import com.nicedevelopments.vomblatt.ui.PrimaryButton
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type

/** Produkt-ID des Einmalkaufs in der Play Console (In-App-Produkt, nicht verbrauchbar). */
const val PRO_PRODUCT_ID = "sheettotabs_premium"

/**
 * „Premium“: einmaliger Kauf über Google Play, aus NoteScan übernommen. Kostenlos bleiben Fotografieren (eine Seite), Tabs, Abspielen
 * mit der Mundharmonika, Tempo, Schleife, Metronom, Transponieren und 25 Lieder; Premium sind alle Lieder (sonst Hörprobe), Begleitung bei
 * eigenen Stücken (die ersten [BANDS] frei), Tempotrainer ([CLIMBS]-mal frei), andere Instrumente, mehrere Seiten/PDF und Export.
 *
 * Der zuletzt von Play gemeldete Stand liegt in den App-Einstellungen („pro“), damit Premium auch ohne Verbindung zum Play Store gilt.
 * Testfassung: Dort gibt es keinen Kauf. Ein Schalter in den Einstellungen ([simulate]) zeigt die App mit und ohne Premium,
 * der Kaufknopf legt denselben Schalter um.
 */
class ProBilling(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("app", Context.MODE_PRIVATE)

    val isPro = mutableStateOf(if (BuildConfig.DEBUG) prefs.getBoolean("simulatePro", true) else prefs.getBoolean("pro", false))
    val price = mutableStateOf<String?>(null)

    /** So oft hat man den Tempotrainer ohne Premium schon laufen lassen. */
    val climbs = androidx.compose.runtime.mutableIntStateOf(prefs.getInt("climbTries", 0))
    fun countClimb() { climbs.intValue++; prefs.edit().putInt("climbTries", climbs.intValue).apply() }
    /** Eigene Stücke, die ohne Premium eine Begleitung haben; ein vergebener Platz bleibt vergeben. */
    val bands = mutableStateOf(prefs.getStringSet("bandPieces", null).orEmpty().toSet())
    fun bandFree(piece: String) = piece in bands.value || bands.value.size < BANDS
    fun takeBand(piece: String) { bands.value += piece; prefs.edit().putStringSet("bandPieces", bands.value).apply() }

    /** Pro-Seite sichtbar (von [require] geöffnet). */
    val sheet = mutableStateOf(false)
    /** Kurze Rückmeldung auf der Pro-Seite, z. B. „nur über Google Play“. */
    val message = mutableStateOf<Int?>(null)

    /** Was man tun wollte, als sich die Premium-Seite öffnete; geht nach dem Kauf weiter. */
    private var wanted: (() -> Unit)? = null
    /** Was auch ohne Premium geht (Beschriftung, Aktion), steht auf der Seite unter dem Kaufknopf. */
    val instead = mutableStateOf<Pair<Int, () -> Unit>?>(null)

    private var details: ProductDetails? = null

    /** Nur Testfassung: so tun, als wäre Premium gekauft oder nicht. */
    fun simulate(on: Boolean) {
        if (!BuildConfig.DEBUG) return
        prefs.edit().putBoolean("simulatePro", on).apply()
        isPro.value = on; message.value = null
    }

    private val client: BillingClient = BillingClient.newBuilder(app)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) handle(purchases)
            else if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refreshPurchases()
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    /** Mit Play abgleichen – auch bei jedem Öffnen der App: neues Handy, Erstattung, abgeschlossene Zahlung. [report]: Ergebnis auf der Premium-Seite sagen. */
    fun start(report: Boolean = false) {
        if (client.isReady) { refresh(report); return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh(report)
                else if (report) message.value = R.string.pro_unavailable
            }
            override fun onBillingServiceDisconnected() = Unit
        })
    }

    /** Führt [action] aus, wenn Pro freigeschaltet ist – sonst öffnet sich die Pro-Seite, und nach dem Kauf geht es mit [action] weiter. */
    fun require(instead: Pair<Int, () -> Unit>? = null, action: () -> Unit) {
        if (isPro.value) action() else { open(); wanted = action; this.instead.value = instead }
    }

    /** Premium-Seite zeigen, auch wenn schon gekauft. */
    fun open() { forget(); message.value = null; sheet.value = true; start() }

    /** Premium-Seite schließen; ist inzwischen gekauft, folgt, was man eigentlich wollte. */
    fun close() {
        val next = wanted.takeIf { isPro.value }
        forget(); sheet.value = false
        next?.invoke()
    }

    /** Die vorgemerkte Aktion gehört zu einem Bildschirm, den es nicht mehr gibt. */
    fun forget() { wanted = null; instead.value = null }

    fun buy(activity: Activity) {
        // Testfassung (z. B. über Firebase verteilt) kann nicht bei Play kaufen: der Knopf schaltet Premium frei.
        if (BuildConfig.DEBUG) {
            simulate(true)
            message.value = R.string.pro_thanks
            return
        }
        val product = details ?: run { message.value = R.string.pro_unavailable; start(); return }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).build()))
            .build()
        if (client.launchBillingFlow(activity, params).responseCode != BillingClient.BillingResponseCode.OK) {
            message.value = R.string.pro_unavailable
        }
    }

    fun restore() {
        if (BuildConfig.DEBUG) { message.value = R.string.pro_none_found; return }
        message.value = null
        start(report = true)
    }

    companion object { const val CLIMBS = 3; const val BANDS = 3 }

    private fun refresh(report: Boolean) {
        refreshPurchases(report)
        val query = QueryProductDetailsParams.newBuilder().setProductList(listOf(
            QueryProductDetailsParams.Product.newBuilder().setProductId(PRO_PRODUCT_ID).setProductType(BillingClient.ProductType.INAPP).build()
        )).build()
        client.queryProductDetailsAsync(query) { result, list ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            val product = list.productDetailsList.firstOrNull { it.productId == PRO_PRODUCT_ID }
            details = product
            price.value = product?.oneTimePurchaseOfferDetails?.formattedPrice
        }
    }

    private fun refreshPurchases(report: Boolean = false) {
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handle(purchases)
                if (report && !isPro.value && message.value == null) message.value = R.string.pro_none_found
            } else if (report) message.value = R.string.pro_unavailable
        }
    }

    private fun handle(purchases: List<Purchase>) {
        if (BuildConfig.DEBUG) return // dort gilt der Schalter
        val owned = purchases.filter { PRO_PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
        // Unbestätigte Käufe erstattet Google nach drei Tagen zurück.
        for (p in owned.filterNot { it.isAcknowledged }) acknowledge(p.purchaseToken)
        val has = owned.isNotEmpty()
        val was = isPro.value
        isPro.value = has
        prefs.edit().putBoolean("pro", owned.isNotEmpty()).apply()
        if (!sheet.value) return
        if (has && !was) message.value = R.string.pro_thanks
        else if (!has && purchases.any { PRO_PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PENDING }) message.value = R.string.pro_pending
    }

    /** Kauf bestätigen; klappt es nicht, noch dreimal mit wachsendem Abstand, danach beim nächsten Öffnen der App. */
    private fun acknowledge(token: String, attempt: Int = 0) {
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()) { result ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) return@acknowledgePurchase
            android.util.Log.w("VomBlatt", "Kauf bestätigen: ${result.responseCode}, Versuch ${attempt + 1}")
            if (attempt < 3) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ acknowledge(token, attempt + 1) }, 3000L shl (2 * attempt))
        }
    }
}

/** Kurzform für die Oberfläche: `pro { … }` führt nur mit Pro aus, sonst Pro-Seite. */
@Composable
fun rememberPro(): ProBilling = (LocalContext.current.applicationContext as VomBlattApp).pro

/** Die Pro-Seite: was Pro enthält, Kaufknopf mit Preis, Kauf wiederherstellen. */
@Composable
fun ProSheet(pro: ProBilling, activity: Activity) {
    if (!pro.sheet.value) return
    val ink = LocalInk.current
    val unlocked = pro.isPro.value
    // eigener Aufbau statt AlertDialog: die Liste rollt, Kaufknopf und „Nicht jetzt“ bleiben immer sichtbar
    // (Querformat, große Schrift)
    Dialog(onDismissRequest = { pro.close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp).widthIn(max = 480.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)).background(ink.surface).padding(horizontal = 24.dp).padding(top = 22.dp, bottom = 8.dp),
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.pro_title), style = Type.title, color = ink.ink)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.pro_lead), style = Type.body, color = ink.ink2)
                Spacer(Modifier.height(12.dp))
                for (f in listOf(R.string.pro_f_songs, R.string.pro_f_band, R.string.pro_f_climb, R.string.pro_f_sound, R.string.pro_f_pages, R.string.pro_f_export)) {
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Check, null, tint = ink.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(f), style = Type.body, color = ink.ink)
                    }
                }
            }
            pro.message.value?.let {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(it), style = Type.label, color = if (it == R.string.pro_thanks || it == R.string.pro_pending) ink.accentText else ink.warn)
            }
            if (!unlocked) {
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    pro.price.value?.let { stringResource(R.string.pro_buy, it) } ?: stringResource(R.string.pro_buy_noprice),
                    null, { pro.buy(activity) }, Modifier.fillMaxWidth(),
                )
                pro.instead.value?.let { (label, action) ->
                    Spacer(Modifier.height(8.dp))
                    com.nicedevelopments.vomblatt.ui.SecondaryButton(stringResource(label), null, { pro.forget(); pro.close(); action() }, Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(4.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (!unlocked) TextButton({ pro.restore() }) { Text(stringResource(R.string.pro_restore)) }
                TextButton({ pro.close() }) { Text(stringResource(if (unlocked) R.string.done else R.string.pro_later)) }
            }
        }
    }
}
