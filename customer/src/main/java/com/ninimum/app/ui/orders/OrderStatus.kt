package com.ninimum.app.ui.orders

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ninimum.app.R

/** The order status name the customer sees (same texts as the MAUI app). Also used by the home page card. */
@Composable
fun orderStatusText(status: String?): String = when (status) {
    "PENDING" -> stringResource(R.string.OrderReceived)
    "CONFIRMED" -> stringResource(R.string.OrderConfirmed)
    "PREPARING" -> stringResource(R.string.BeingPrepared)
    "READY" -> stringResource(R.string.OrderReady)
    "ON_THE_WAY" -> stringResource(R.string.OutForDelivery)
    "DELIVERED" -> stringResource(R.string.Delivered)
    "RETURNING" -> stringResource(R.string.OrderReturning)
    "RETURNED" -> stringResource(R.string.OrderReturned)
    "CANCELLED" -> stringResource(R.string.OrderCancelled)
    else -> status ?: "—"
}
