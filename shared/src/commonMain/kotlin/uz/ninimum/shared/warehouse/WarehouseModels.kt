package uz.ninimum.shared.warehouse

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import uz.ninimum.shared.Flag

/** Warehouse worker (server: warehouse-app/login, warehouse-app/me). The token comes in the answer itself. */
@Serializable
data class WarehouseWorker(
    @SerialName("worker_code") val code: String = "",
    @SerialName("full_name") val name: String = "",
    val token: String = "",
)

/** Where the server reserved a product's goods: shelf, batch and expiry the picker takes them from (TZ v12 B6). */
@Serializable
data class BatchPick(
    @SerialName("product_id") val productId: Long = 0,
    @SerialName("location_code") val location: String? = null,
    @SerialName("batch_number") val batch: String? = null,
    @SerialName("expiry_text") val expiry: String? = null,
    @SerialName("held_quantity") val held: Long = 0,
)

@Serializable
data class WarehouseOrderItem(
    @SerialName("product_id") val id: Long = 0,
    @SerialName("product_name") val name: String = "",
    @SerialName("product_image_url") val imageUrl: String? = null,
    val barcode: String? = null,
    @SerialName("storage_location") val storageLocation: String? = null,
    @SerialName("required_quantity") val required: Int = 0,
    @SerialName("checked_quantity") val checked: Int = 0,
)

/** An order as the warehouse sees it (packing or a return to receive). */
@Serializable
data class WarehouseOrder(
    val id: Long = 0,
    @SerialName("order_number") val number: String = "",
    @SerialName("preparation_status") val status: String = "WAITING",
    @SerialName("worker_code") val worker: String? = null,
    @SerialName("payment_status") val payment: String = "",
    @SerialName("order_status") val orderStatus: String = "",
    /** "TAXI": fast delivery by an outside taxi — pack it first. */
    @SerialName("delivery_method") val deliveryMethod: String? = null,
    val note: String? = null,
    @SerialName("return_photo") val returnPhoto: String? = null,
    @SerialName("return_reason") val returnReason: String? = null,
    @SerialName("partial_return_status") val partialReturnStatus: String? = null,
    val quantity: Int = 0,
    val items: List<WarehouseOrderItem> = emptyList(),
    @SerialName("batch_allocations") val picks: List<BatchPick> = emptyList(),
) {
    val taxiMark: String get() = if (deliveryMethod == "TAXI") "  🚕 TAKSI" else ""
}

@Serializable
data class WarehouseOrderPage(val items: List<WarehouseOrder> = emptyList(), val total: Int = 0)

@Serializable
data class InventoryStatus(val enabled: Flag = false)

@Serializable
data class CountDocument(
    val id: Long = 0,
    val status: String = "",
    @SerialName("location_code") val locationCode: String? = null,
    val reason: String? = null,
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class CountDocumentPage(val items: List<CountDocument> = emptyList(), val total: Int = 0)

/** One batch in a count (the expected quantity is not sent: blind count). */
@Serializable
data class CountLine(
    @SerialName("batch_id") val batchId: Long = 0,
    @SerialName("product_name") val productName: String = "",
    @SerialName("batch_number") val batchNumber: String? = null,
    /** Epoch milliseconds, or a date text in older rows. */
    @SerialName("expiry_date") val expiry: JsonElement? = null,
    val barcode: String? = null,
)

@Serializable
data class CountPayload(val lines: List<CountLine> = emptyList())

@Serializable
data class CountDetail(val id: Long = 0, val status: String = "", val payload: CountPayload = CountPayload())

@Serializable
data class BinLocation(val id: Long = 0, val code: String = "", val name: String? = null)

@Serializable
data class BatchRow(
    val id: Long = 0,
    @SerialName("product_name") val productName: String = "",
    val barcode: String? = null,
    @SerialName("batch_number") val batchNumber: String? = null,
    @SerialName("expiry_date") val expiry: JsonElement? = null,
    @SerialName("available_quantity") val available: Long = 0,
    @SerialName("physical_quantity") val physical: Long = 0,
    @SerialName("count_document") val countDocument: Long? = null,
)

@Serializable
data class BinInfo(val location: BinLocation = BinLocation(), val batches: List<BatchRow> = emptyList())
