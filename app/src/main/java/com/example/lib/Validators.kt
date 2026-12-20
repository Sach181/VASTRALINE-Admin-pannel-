package com.example.lib

data class ProductFormErrors(
    val title: String? = null,
    val sku: String? = null,
    val hsnCode: String? = null,
    val gstRate: String? = null,
    val brand: String? = null,
    val fabric: String? = null,
    val category: String? = null,
    val basePrice: String? = null,
    val variants: String? = null,
) {
    val isValid: Boolean
        get() = title == null &&
            sku == null &&
            hsnCode == null &&
            gstRate == null &&
            brand == null &&
            fabric == null &&
            category == null &&
            basePrice == null &&
            variants == null
}

data class StoreSettingsErrors(
    val storeName: String? = null,
    val supportEmail: String? = null,
    val gstin: String? = null,
    val addressLine: String? = null,
    val city: String? = null,
    val pincode: String? = null,
    val commissionPercent: String? = null,
    val cycleDays: String? = null,
) {
    val isValid: Boolean
        get() = storeName == null &&
            supportEmail == null &&
            gstin == null &&
            addressLine == null &&
            city == null &&
            pincode == null &&
            commissionPercent == null &&
            cycleDays == null
}

data class CouponFormErrors(
    val code: String? = null,
    val discountValue: String? = null,
    val minCartValue: String? = null,
    val usageLimit: String? = null,
    val categories: String? = null,
) {
    val isValid: Boolean
        get() = code == null &&
            discountValue == null &&
            minCartValue == null &&
            usageLimit == null &&
            categories == null
}

data class PincodeRuleErrors(
    val pincode: String? = null,
    val city: String? = null,
    val estimatedDays: String? = null,
) {
    val isValid: Boolean get() = pincode == null && city == null && estimatedDays == null
}

object Validators {
    private val skuRegex = Regex("^[A-Z0-9][A-Z0-9_-]{2,23}$")
    private val hsnRegex = Regex("^[0-9]{4,8}$")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val gstinRegex = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val couponCodeRegex = Regex("^[A-Z0-9]{4,16}$")

    fun validateProductForm(
        title: String,
        sku: String,
        hsnCode: String,
        gstRateInput: String,
        brand: String,
        fabric: String,
        category: String,
        basePriceInput: String,
        variantCount: Int,
        isPublishing: Boolean,
    ): ProductFormErrors {
        val price = basePriceInput.trim().toDoubleOrNull()
        val gst = gstRateInput.trim().toDoubleOrNull()
        return ProductFormErrors(
            title = when {
                title.trim().length < 3 -> "Product title must be at least 3 characters"
                title.trim().length > 120 -> "Title cannot exceed 120 characters"
                else -> null
            },
            sku = when {
                sku.trim().isEmpty() -> "Base SKU is required"
                !skuRegex.matches(sku.trim().uppercase()) -> "Use 3–24 uppercase letters, numbers, '-' or '_'"
                else -> null
            },
            hsnCode = when {
                hsnCode.trim().isEmpty() -> "HSN code is required (e.g. 6205)"
                !hsnRegex.matches(hsnCode.trim()) -> "HSN must be 4–8 digits"
                else -> null
            },
            gstRate = when {
                gst == null -> "Enter a valid GST %"
                gst < 0.0 || gst > 28.0 -> "GST rate must be between 0% and 28%"
                else -> null
            },
            brand = if (brand.trim().length < 2) "Brand name is required" else null,
            fabric = if (fabric.trim().length < 2) "Fabric / material is required" else null,
            category = if (category.isBlank()) "Select a category" else null,
            basePrice = when {
                price == null -> "Enter a valid INR price"
                price <= 0.0 -> "Price must be greater than ₹0"
                else -> null
            },
            variants = if (isPublishing && variantCount <= 0) {
                "Add at least one Size × Color variant before publishing"
            } else {
                null
            },
        )
    }

    fun validateStoreSettings(
        storeName: String,
        supportEmail: String,
        gstin: String,
        addressLine: String,
        city: String,
        pincode: String,
        commissionInput: String,
        cycleDaysInput: String,
    ): StoreSettingsErrors {
        val commission = commissionInput.trim().toDoubleOrNull()
        val cycleDays = cycleDaysInput.trim().toIntOrNull()
        return StoreSettingsErrors(
            storeName = if (storeName.trim().length < 2) "Store name must be at least 2 characters" else null,
            supportEmail = if (!emailRegex.matches(supportEmail.trim())) "Enter a valid support email" else null,
            gstin = if (!gstinRegex.matches(gstin.trim().uppercase())) "Invalid 15-character GSTIN" else null,
            addressLine = if (addressLine.trim().length < 6) "Enter full Indian warehouse/dispatch street address" else null,
            city = if (city.trim().length < 2) "City is required" else null,
            pincode = if (!Formatters.isValidIndianPincode(pincode)) "Enter a valid 6-digit Indian pincode" else null,
            commissionPercent = if (commission == null || commission < 0.0 || commission > 45.0) "0% – 45% allowed" else null,
            cycleDays = if (cycleDays == null || cycleDays !in 1..30) "1 – 30 days allowed" else null,
        )
    }

    fun validateCouponForm(
        code: String,
        isPercent: Boolean,
        discountInput: String,
        minCartInput: String,
        usageLimitInput: String,
        selectedCategoriesCount: Int,
    ): CouponFormErrors {
        val discount = discountInput.trim().toDoubleOrNull()
        val minCart = minCartInput.trim().toDoubleOrNull()
        val limit = usageLimitInput.trim().toIntOrNull()
        return CouponFormErrors(
            code = if (!couponCodeRegex.matches(code.trim().uppercase())) "4–16 uppercase letters/numbers (e.g. VASTRA20)" else null,
            discountValue = when {
                discount == null || discount <= 0.0 -> "Enter discount > 0"
                isPercent && discount > 80.0 -> "Percent discount cannot exceed 80%"
                else -> null
            },
            minCartValue = if (minCart == null || minCart < 0.0) "Enter valid min cart in ₹" else null,
            usageLimit = if (limit == null || limit <= 0) "Enter usage limit >= 1" else null,
            categories = if (selectedCategoriesCount == 0) "Select at least one category" else null,
        )
    }

    fun validatePincodeRule(pincode: String, city: String, daysInput: String): PincodeRuleErrors {
        val days = daysInput.trim().toIntOrNull()
        return PincodeRuleErrors(
            pincode = if (!Formatters.isValidIndianPincode(pincode)) "Enter valid 6-digit Indian pincode" else null,
            city = if (city.trim().length < 2) "Enter city/state" else null,
            estimatedDays = if (days == null || days !in 1..21) "1–21 days" else null,
        )
    }

    fun validateRejectionReason(reason: String): String? {
        val trimmed = reason.trim()
        return when {
            trimmed.isEmpty() -> "Rejection reason is required"
            trimmed.length < 10 -> "Enter at least 10 characters explaining the rejection"
            else -> null
        }
    }

    fun validateStockQuantity(input: String): String? {
        val parsed = input.trim().toIntOrNull()
        return when {
            input.isBlank() -> "Required"
            parsed == null -> "Integer only"
            parsed < 0 -> "Cannot be < 0"
            parsed > 999_999 -> "Too large"
            else -> null
        }
    }
}
