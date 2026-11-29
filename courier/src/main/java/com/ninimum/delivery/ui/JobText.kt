package com.ninimum.delivery.ui

import com.ninimum.delivery.CourierApp
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts
import uz.ninimum.shared.delivery.DeliveryJob
import java.text.NumberFormat
import java.util.Locale

/** Texts of a delivery job, the same as the MAUI DeliveryJob model shows them. */
object JobText {
    /** "#000126". */
    fun number(job: DeliveryJob) = "#%06d".format(job.orderId)

    /** "1 500 so'm" (thousands with a space, straight apostrophe, like the MAUI PriceText). */
    fun price(job: DeliveryJob) = Texts[R.string.JobPrice, spaced(job.totalPrice)]

    fun productCount(job: DeliveryJob) = Texts[R.string.ProductsCount, job.productCount]

    fun phone(job: DeliveryJob) = if (job.customerPhone.isNullOrBlank()) Texts[R.string.NotAssignedPhone] else job.customerPhone!!

    fun status(job: DeliveryJob): String = when {
        job.partialReturnStatus != null ->
            Texts.byName(if (job.partialReturnStatus == "RECEIVED") "PartialReturnReceived" else "PartialReturnPending")
        job.orderStatus == "RETURNED" -> Texts.byName("OrderReturned")
        job.orderStatus == "RETURNING" -> Texts.byName("OrderReturning")
        else -> when (job.jobStatus) {
            "WAITING_ASSIGNMENT" -> Texts[R.string.Waiting]
            "ACCEPTED" -> Texts[R.string.Accepted]
            "ON_THE_WAY" -> Texts[R.string.OnTheWay]
            "DELIVERED" -> Texts[R.string.Delivered]
            "FAILED" -> Texts[R.string.Failed]
            "CANCELLED" -> Texts[R.string.Cancelled]
            else -> job.jobStatus
        }
    }

    /** "Product: 2" lines of a partial return. */
    fun partialReturnLines(job: DeliveryJob) =
        job.partialReturn?.items?.joinToString("\n") { "${it.productName}: ${it.quantity}" }.orEmpty()

    /** Refund with two decimals in the app language's number format (MAUI "{0:N2} so‘m"). */
    fun refund(job: DeliveryJob): String {
        val amount = job.partialReturn?.refundAmount ?: return ""
        val format = NumberFormat.getNumberInstance(locale()).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return Texts[R.string.RefundPrice, format.format(amount)]
    }

    /** A product line total in the app language's number format (MAUI "{0:N0} so‘m"). */
    fun productTotal(amount: Double): String =
        Texts[R.string.ProductPrice, NumberFormat.getIntegerInstance(locale()).format(amount)]

    /** "5131,9 km" (one decimal in the app language's format, MAUI "{0:0.0} km"). */
    fun km(value: Double): String = "%.1f km".format(locale(), value)

    fun spaced(amount: Double): String = "%,d".format(Locale.US, amount.toLong()).replace(',', ' ')

    private fun locale() = Locale(CourierApp.instance.store.language)

    /** Server image links are usually absolute; a relative path gets the Ninimum host. */
    fun imageUrl(path: String?): String? = when {
        path.isNullOrBlank() -> null
        path.startsWith("http") -> path
        else -> "https://ninimum.uz/" + path.trimStart('/')
    }
}
