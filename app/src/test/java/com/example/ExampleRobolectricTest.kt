package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.VastraMockRepository
import com.example.domain.OrderStatus
import com.example.domain.ReturnStatus
import com.example.lib.Formatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Vastraline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Vastraline", context.getString(R.string.app_name))
    }

    @Test
    fun `product stock always equals sum of warehouse inventory cells before and after updates`() = runTest {
        val repo = VastraMockRepository()
        val initial = repo.fetchSnapshot().getOrThrow()

        // Verify initial invariant for every product
        initial.products.forEach { prod ->
            val productTotal = prod.variants.sumOf { it.stock }
            val warehouseTotal = initial.inventory.filter { it.productId == prod.id }.sumOf { it.stock }
            assertEquals("Stock mismatch for ${prod.sku}", warehouseTotal, productTotal)
        }

        // Update a single warehouse cell and assert product total + audit log stay in sync
        repo.updateInventoryCell("INV-4", 14, "Rajesh (Packer)")
        val afterEdit = repo.state.value
        val linenProduct = afterEdit.products.first { it.id == "VST-PRD-101" }
        val linenWarehouseSum = afterEdit.inventory.filter { it.productId == "VST-PRD-101" }.sumOf { it.stock }
        assertEquals(linenWarehouseSum, linenProduct.variants.sumOf { it.stock })
        assertEquals(14, afterEdit.inventoryAuditLog.first().toStock)
    }

    @Test
    fun `settlement math and return exchange decrement warehouse stock accurately`() = runTest {
        val repo = VastraMockRepository()
        val snap = repo.fetchSnapshot().getOrThrow()

        snap.settlements.forEach { s ->
            val expectedNet = Formatters.calculateNetPayout(s.grossSalesInr, s.commissionFeeInr, s.gatewayFeeInr, s.gstOnFeesInr)
            assertEquals(expectedNet, s.netPayoutInr, 0.01)
        }

        val xlBefore = snap.inventory.filter { it.productId == "VST-PRD-101" && it.size == "XL" }.sumOf { it.stock }
        repo.resolveReturn("RET-501", ReturnStatus.EXCHANGED, "Exchanged to XL", "XL")
        val afterExchange = repo.state.value
        val xlAfter = afterExchange.inventory.filter { it.productId == "VST-PRD-101" && it.size == "XL" }.sumOf { it.stock }
        assertEquals(xlBefore - 1, xlAfter)

        val orderRes = repo.updateOrderStatus("VST-80421", OrderStatus.PACKED, "Packed at Bengaluru FC")
        assertTrue(orderRes.isSuccess)
    }
}
