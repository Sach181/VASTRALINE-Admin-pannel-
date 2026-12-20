package com.example

import com.example.lib.Formatters
import com.example.lib.Validators
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class FormattersAndValidatorsTest {

    @Test
    fun `formatInr formats Indian lakhs and crores accurately`() {
        assertEquals("₹949", Formatters.formatInr(949.0))
        assertEquals("₹12,45,890", Formatters.formatInr(1_245_890.0))
        assertEquals("₹1,05,40,250.50", Formatters.formatInr(10_540_250.5, includeDecimals = true))
        assertEquals("-₹4,500", Formatters.formatInr(-4500.0))
    }

    @Test
    fun `formatDate uses Indian DD MMM YYYY format`() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 10, 0, 0)
        }
        assertEquals("20 Dec 2026", Formatters.formatDate(cal.timeInMillis))
    }

    @Test
    fun `apparel GST slab suggests 5 percent up to 1000 and 12 percent above 1000`() {
        assertEquals(5.0, Formatters.suggestApparelGstRate(899.0), 0.001)
        assertEquals(5.0, Formatters.suggestApparelGstRate(1000.0), 0.001)
        assertEquals(12.0, Formatters.suggestApparelGstRate(1001.0), 0.001)
        assertEquals(12.0, Formatters.suggestApparelGstRate(1899.0), 0.001)

        assertEquals(47.45, Formatters.calculateGstAmount(949.0, 5.0), 0.001)
        assertEquals(996.45, Formatters.calculatePriceWithGst(949.0, 5.0), 0.001)
        assertEquals(227.88, Formatters.calculateGstAmount(1899.0, 12.0), 0.001)
    }

    @Test
    fun `settlement net payout equals gross minus commission minus gateway fee minus GST on fees`() {
        val gross = 1_62_500.0
        val commission = 22_750.0
        val gatewayFee = 3_250.0
        val gstOnFees = 4_680.0
        val net = Formatters.calculateNetPayout(gross, commission, gatewayFee, gstOnFees)
        assertEquals(1_31_820.0, net, 0.001)
    }

    @Test
    fun `indian pincode and CSV stock import parser validate accurately`() {
        assertTrue(Formatters.isValidIndianPincode("560038"))
        assertTrue(Formatters.isValidIndianPincode("110024"))
        assertFalse(Formatters.isValidIndianPincode("056003")) // cannot start with 0
        assertFalse(Formatters.isValidIndianPincode("56003")) // only 5 digits

        val rows = Formatters.parseStockImportCsv(
            "sku,size,warehouse,quantity\n" +
                "VST-LIN-101-L-SKY,L,Bengaluru FC,16\n" +
                "VST-OXF-204-L-NVY,L,Delhi NCR Hub,-2",
        )
        assertEquals(2, rows.size)
        assertNull(rows[0].error)
        assertEquals(16, rows[0].quantity)
        assertNotNull(rows[1].error)
    }

    @Test
    fun `validateProductForm, StoreSettings, CouponForm, and PincodeRule enforce inline errors`() {
        val prodInvalid = Validators.validateProductForm(
            title = "Ab",
            sku = "bad!",
            hsnCode = "12",
            gstRateInput = "35",
            brand = "",
            fabric = "",
            category = "Shirts",
            basePriceInput = "0",
            variantCount = 0,
            isPublishing = true,
        )
        assertFalse(prodInvalid.isValid)
        assertNotNull(prodInvalid.title)
        assertNotNull(prodInvalid.sku)
        assertNotNull(prodInvalid.hsnCode)
        assertNotNull(prodInvalid.gstRate)
        assertNotNull(prodInvalid.variants)

        val settingsValid = Validators.validateStoreSettings(
            storeName = "Vastra Apparel Pvt Ltd",
            supportEmail = "care@vastra.in",
            gstin = "29AABCV8421R1Z7",
            addressLine = "Plot 14, Apparel Park",
            city = "Bengaluru",
            pincode = "560058",
            commissionInput = "12.0",
            cycleDaysInput = "7",
        )
        assertTrue(settingsValid.isValid)

        val couponInvalid = Validators.validateCouponForm("ab", true, "90", "-10", "0", 0)
        assertFalse(couponInvalid.isValid)

        val pinInvalid = Validators.validatePincodeRule("012345", "", "99")
        assertFalse(pinInvalid.isValid)
    }
}
