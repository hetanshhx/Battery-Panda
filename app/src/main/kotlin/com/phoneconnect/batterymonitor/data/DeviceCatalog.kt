package com.phoneconnect.batterymonitor.data

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class DualCellHint(
    val typicalCapacityMah: Int,
    val note: String
)

object DeviceCatalog {
    fun lookupModelName(context: Context, brand: String, model: String): String {
        val upper = model.trim().uppercase(Locale.US)
        val matched = runCatching {
            context.assets.open("device_models.tsv").use { raw ->
                BufferedReader(InputStreamReader(raw, Charsets.UTF_8)).use { reader ->
                    var line: String? = reader.readLine()
                    var found: String? = null
                    while (line != null) {
                        val tabIdx = line.indexOf('\t')
                        if (tabIdx > 0) {
                            val key = line.substring(0, tabIdx)
                            if (key == upper) {
                                found = line.substring(tabIdx + 1)
                                break
                            }
                        }
                        line = reader.readLine()
                    }
                    found
                }
            }
        }.getOrNull()

        return when {
            !matched.isNullOrBlank() -> matched
            model.startsWith(brand, ignoreCase = true) -> model
            else -> "$brand $model"
        }
    }

    fun lookupSocName(context: Context, rawSoc: String): String {
        val code = rawSoc.trim().uppercase(Locale.US)
        if (code.isBlank()) return "Unknown"
        val matched = runCatching {
            context.assets.open("soc_catalog.tsv").use { raw ->
                BufferedReader(InputStreamReader(raw, Charsets.UTF_8)).use { reader ->
                    var line: String? = reader.readLine()
                    var found: String? = null
                    while (line != null) {
                        val tabIdx = line.indexOf('\t')
                        if (tabIdx > 0) {
                            val key = line.substring(0, tabIdx)
                            if (code.contains(key)) {
                                found = line.substring(tabIdx + 1)
                                break
                            }
                        }
                        line = reader.readLine()
                    }
                    found
                }
            }
        }.getOrNull()
        return matched ?: rawSoc
    }

    fun lookupDualCellHint(model: String, marketingName: String): DualCellHint? {
        val combined = "${model.uppercase(Locale.US)} ${marketingName.uppercase(Locale.US)}"
        return when {
            combined.contains("ONEPLUS 13") -> DualCellHint(6000, "OnePlus 13 uses a dual-cell SuperVOOC battery (~6000 mAh).")
            combined.contains("ONEPLUS 12R") -> DualCellHint(5500, "OnePlus 12R uses a dual-cell SuperVOOC battery (~5500 mAh).")
            combined.contains("ONEPLUS 12") -> DualCellHint(5400, "OnePlus 12 uses a dual-cell SuperVOOC battery (~5400 mAh).")
            combined.contains("ONEPLUS 11") || combined.contains("ONEPLUS 10") || combined.contains("ONEPLUS 9") || combined.contains("ONEPLUS 8T") ->
                DualCellHint(5000, "This OnePlus model uses a dual-cell Warp/SuperVOOC battery (~4500–5000 mAh).")
            combined.contains("REALME GT") ->
                DualCellHint(5000, "Realme GT fast-charging models typically use a dual-cell battery (~4500–5500 mAh).")
            combined.contains("OPPO FIND X") || combined.contains("OPPO RENO") ->
                DualCellHint(5000, "Oppo SuperVOOC models (65W+) often use a dual-cell battery.")
            combined.contains("IQOO") ->
                DualCellHint(5000, "iQOO FlashCharge models (80W+) often use a dual-cell battery.")
            combined.contains("12 PRO") && combined.contains("XIAOMI") ->
                DualCellHint(4600, "Xiaomi 120W HyperCharge models often use a dual-cell battery.")
            else -> null
        }
    }
}
