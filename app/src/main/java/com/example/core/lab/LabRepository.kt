package com.example.core.lab

import android.content.Context
import com.example.core.security.KeystoreKeyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local-first encrypted store for Lab modules (Goals, Projects & RAB, Wedding Planner).
 * Uses Android Keystore AES-256-GCM encryption via [KeystoreKeyManager] stored inside
 * `noBackupFilesDir` without modifying the core Room SQLCipher v1 ledger schema.
 */
class LabRepository(
    private val context: Context,
    private val keyManager: KeystoreKeyManager
) {
    companion object {
        private const val STORE_FILENAME = "rd_lab_store_v1.bin"
    }

    private val storeFile: File
        get() = File(context.noBackupFilesDir, STORE_FILENAME)

    private val _data = MutableStateFlow(LabStoreData())
    val data: StateFlow<LabStoreData> = _data.asStateFlow()

    private val _storageWarning = MutableStateFlow<String?>(null)
    val storageWarning: StateFlow<String?> = _storageWarning.asStateFlow()

    private var loaded = false

    suspend fun ensureLoaded() {
        if (loaded) return
        withContext(Dispatchers.IO) {
            val f = storeFile
            if (!f.exists() || f.length() == 0L) {
                loaded = true
                return@withContext
            }
            val decrypted = runCatching { keyManager.decryptLocalSnapshot(f.readBytes()) }.getOrNull()
            if (decrypted != null) {
                val parsed = runCatching { decodeStore(String(decrypted, Charsets.UTF_8)) }.getOrNull()
                if (parsed != null) {
                    _data.value = parsed
                    _storageWarning.value = null
                } else {
                    _storageWarning.value = "Data Lab lokal tidak dapat dibaca. Perubahan baru akan menulis ulang file terenkripsi."
                }
            } else {
                _storageWarning.value = "Kunci enkripsi data Lab tidak tersedia di perangkat ini; perubahan hanya tersimpan sementara."
            }
            loaded = true
        }
    }

    private suspend fun persist(next: LabStoreData) {
        _data.value = next
        withContext(Dispatchers.IO) {
            try {
                val jsonBytes = encodeStore(next).toByteArray(Charsets.UTF_8)
                val encrypted = keyManager.encryptLocalSnapshot(jsonBytes)
                val tmp = File(context.noBackupFilesDir, "$STORE_FILENAME.tmp")
                tmp.writeBytes(encrypted)
                if (!tmp.renameTo(storeFile)) {
                    storeFile.writeBytes(encrypted)
                    tmp.delete()
                }
                _storageWarning.value = null
            } catch (_: Exception) {
                _storageWarning.value = "Enkripsi lokal tidak aktif di lingkungan ini; data hanya tersimpan di memori sesi."
            }
        }
    }

    // ---- RD Goals ----
    suspend fun addGoal(title: String, category: GoalCategory, targetMinor: Long, targetDateLabel: String, note: String) {
        val current = _data.value
        val item = GoalItem(
            title = title.trim(),
            category = category,
            targetMinor = targetMinor.coerceAtLeast(1L),
            savedMinor = 0L,
            targetDateLabel = targetDateLabel.trim(),
            note = note.trim()
        )
        persist(current.copy(goals = listOf(item) + current.goals))
    }

    suspend fun adjustGoalBalance(goalId: String, deltaMinor: Long) {
        val current = _data.value
        val updated = current.goals.map { g ->
            if (g.id == goalId) g.copy(savedMinor = (g.savedMinor + deltaMinor).coerceAtLeast(0L)) else g
        }
        persist(current.copy(goals = updated))
    }

    suspend fun deleteGoal(goalId: String) {
        val current = _data.value
        persist(current.copy(goals = current.goals.filterNot { it.id == goalId }))
    }

    // ---- RD Projects & RAB ----
    suspend fun addProject(name: String, fundingSource: String, downPaymentMinor: Long) {
        val current = _data.value
        val proj = ProjectRab(
            name = name.trim(),
            fundingSource = fundingSource.trim().ifBlank { "Kas Utama" },
            downPaymentMinor = downPaymentMinor.coerceAtLeast(0L)
        )
        persist(current.copy(projects = listOf(proj) + current.projects))
    }

    suspend fun deleteProject(projectId: String) {
        val current = _data.value
        persist(current.copy(projects = current.projects.filterNot { it.id == projectId }))
    }

    suspend fun addRabItem(
        projectId: String,
        groupName: String,
        itemName: String,
        estimatedMinor: Long,
        actualMinor: Long,
        status: RabItemStatus
    ) {
        val current = _data.value
        val newItem = RabItem(
            groupName = groupName.trim().ifBlank { "Umum" },
            itemName = itemName.trim(),
            estimatedMinor = estimatedMinor.coerceAtLeast(0L),
            actualMinor = actualMinor.coerceAtLeast(0L),
            status = status
        )
        val updated = current.projects.map { p ->
            if (p.id == projectId) p.copy(items = p.items + newItem) else p
        }
        persist(current.copy(projects = updated))
    }

    suspend fun updateRabItem(projectId: String, item: RabItem) {
        val current = _data.value
        val updated = current.projects.map { p ->
            if (p.id == projectId) {
                p.copy(items = p.items.map { existing -> if (existing.id == item.id) item else existing })
            } else p
        }
        persist(current.copy(projects = updated))
    }

    suspend fun deleteRabItem(projectId: String, itemId: String) {
        val current = _data.value
        val updated = current.projects.map { p ->
            if (p.id == projectId) p.copy(items = p.items.filterNot { it.id == itemId }) else p
        }
        persist(current.copy(projects = updated))
    }

    // ---- RD Wedding Planner ----
    suspend fun updateWeddingConfig(coupleTitle: String, guestCount: Int, cateringPerPaxMinor: Long, targetBudgetMinor: Long) {
        val current = _data.value
        persist(
            current.copy(
                weddingPlan = current.weddingPlan.copy(
                    coupleTitle = coupleTitle.trim().ifBlank { "Rencana Pernikahan" },
                    guestCount = guestCount.coerceIn(1, 50_000),
                    cateringPerPaxMinor = cateringPerPaxMinor.coerceAtLeast(0L),
                    totalBudgetTargetMinor = targetBudgetMinor.coerceAtLeast(0L)
                )
            )
        )
    }

    suspend fun applyWeddingTemplate() {
        val current = _data.value
        val plan = current.weddingPlan
        val cateringTotal = plan.estimatedCateringMinor.coerceAtLeast(15_000_000L)
        val templateVendors = listOf(
            WeddingVendor(category = "Katering", vendorName = "Katering (${plan.guestCount} pax)", contractMinor = cateringTotal, status = VendorPaymentStatus.BOOKED, dueLabel = "H-30"),
            WeddingVendor(category = "Venue & Gedung", vendorName = "Sewa Venue / Aula", contractMinor = 18_000_000L, status = VendorPaymentStatus.BOOKED, dueLabel = "H-60"),
            WeddingVendor(category = "Dekorasi", vendorName = "Pelaminan & Bunga", contractMinor = 12_000_000L, status = VendorPaymentStatus.BOOKED, dueLabel = "H-30"),
            WeddingVendor(category = "Dokumentasi", vendorName = "Foto & Video Liputan", contractMinor = 8_500_000L, status = VendorPaymentStatus.BOOKED, dueLabel = "H-14"),
            WeddingVendor(category = "Rias & Busana", vendorName = "MUA & Attire Pengantin", contractMinor = 9_000_000L, status = VendorPaymentStatus.BOOKED, dueLabel = "H-21"),
            WeddingVendor(category = "Akad & Administrasi", vendorName = "KUA, Mahar & Penghulu", contractMinor = 5_000_000L, status = VendorPaymentStatus.BOOKED, dueLabel = "H-45"),
            WeddingVendor(category = "Undangan & Souvenir", vendorName = "Undangan Digital & Cetak", contractMinor = 4_500_000L, status = VendorPaymentStatus.BOOKED, dueLabel = "H-30")
        )
        persist(current.copy(weddingPlan = plan.copy(vendors = templateVendors)))
    }

    suspend fun addWeddingVendor(category: String, name: String, contractMinor: Long, paidMinor: Long, status: VendorPaymentStatus, dueLabel: String) {
        val current = _data.value
        val vendor = WeddingVendor(
            category = category.trim().ifBlank { "Vendor" },
            vendorName = name.trim(),
            contractMinor = contractMinor.coerceAtLeast(0L),
            paidMinor = paidMinor.coerceAtLeast(0L),
            status = status,
            dueLabel = dueLabel.trim()
        )
        persist(current.copy(weddingPlan = current.weddingPlan.copy(vendors = current.weddingPlan.vendors + vendor)))
    }

    suspend fun updateWeddingVendor(vendor: WeddingVendor) {
        val current = _data.value
        val nextVendors = current.weddingPlan.vendors.map { if (it.id == vendor.id) vendor else it }
        persist(current.copy(weddingPlan = current.weddingPlan.copy(vendors = nextVendors)))
    }

    suspend fun deleteWeddingVendor(vendorId: String) {
        val current = _data.value
        val nextVendors = current.weddingPlan.vendors.filterNot { it.id == vendorId }
        persist(current.copy(weddingPlan = current.weddingPlan.copy(vendors = nextVendors)))
    }

    // ---- Serialization (org.json, zero extra dependencies) ----
    private fun encodeStore(store: LabStoreData): String {
        val root = JSONObject()

        val goalsArr = JSONArray()
        store.goals.forEach { g ->
            goalsArr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("title", g.title)
                    put("category", g.category.name)
                    put("targetMinor", g.targetMinor)
                    put("savedMinor", g.savedMinor)
                    put("targetDateLabel", g.targetDateLabel)
                    put("note", g.note)
                    put("createdAtUtc", g.createdAtUtc)
                }
            )
        }
        root.put("goals", goalsArr)

        val projArr = JSONArray()
        store.projects.forEach { p ->
            val itemsArr = JSONArray()
            p.items.forEach { i ->
                itemsArr.put(
                    JSONObject().apply {
                        put("id", i.id)
                        put("groupName", i.groupName)
                        put("itemName", i.itemName)
                        put("estimatedMinor", i.estimatedMinor)
                        put("actualMinor", i.actualMinor)
                        put("status", i.status.name)
                        put("note", i.note)
                    }
                )
            }
            projArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("fundingSource", p.fundingSource)
                    put("downPaymentMinor", p.downPaymentMinor)
                    put("createdAtUtc", p.createdAtUtc)
                    put("items", itemsArr)
                }
            )
        }
        root.put("projects", projArr)

        val wp = store.weddingPlan
        val vendorArr = JSONArray()
        wp.vendors.forEach { v ->
            vendorArr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("category", v.category)
                    put("vendorName", v.vendorName)
                    put("contractMinor", v.contractMinor)
                    put("paidMinor", v.paidMinor)
                    put("status", v.status.name)
                    put("dueLabel", v.dueLabel)
                }
            )
        }
        root.put(
            "weddingPlan",
            JSONObject().apply {
                put("coupleTitle", wp.coupleTitle)
                put("guestCount", wp.guestCount)
                put("cateringPerPaxMinor", wp.cateringPerPaxMinor)
                put("totalBudgetTargetMinor", wp.totalBudgetTargetMinor)
                put("vendors", vendorArr)
            }
        )
        return root.toString()
    }

    private fun decodeStore(raw: String): LabStoreData {
        val root = JSONObject(raw)

        val goals = mutableListOf<GoalItem>()
        val goalsArr = root.optJSONArray("goals") ?: JSONArray()
        for (i in 0 until goalsArr.length()) {
            val o = goalsArr.optJSONObject(i) ?: continue
            goals.add(
                GoalItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    category = GoalCategory.fromCode(o.optString("category")),
                    targetMinor = o.optLong("targetMinor", 0L),
                    savedMinor = o.optLong("savedMinor", 0L),
                    targetDateLabel = o.optString("targetDateLabel"),
                    note = o.optString("note"),
                    createdAtUtc = o.optLong("createdAtUtc", System.currentTimeMillis())
                )
            )
        }

        val projects = mutableListOf<ProjectRab>()
        val projArr = root.optJSONArray("projects") ?: JSONArray()
        for (i in 0 until projArr.length()) {
            val po = projArr.optJSONObject(i) ?: continue
            val items = mutableListOf<RabItem>()
            val itemsArr = po.optJSONArray("items") ?: JSONArray()
            for (j in 0 until itemsArr.length()) {
                val io = itemsArr.optJSONObject(j) ?: continue
                items.add(
                    RabItem(
                        id = io.optString("id"),
                        groupName = io.optString("groupName", "Umum"),
                        itemName = io.optString("itemName"),
                        estimatedMinor = io.optLong("estimatedMinor", 0L),
                        actualMinor = io.optLong("actualMinor", 0L),
                        status = RabItemStatus.fromCode(io.optString("status")),
                        note = io.optString("note")
                    )
                )
            }
            projects.add(
                ProjectRab(
                    id = po.optString("id"),
                    name = po.optString("name"),
                    fundingSource = po.optString("fundingSource", "Kas Utama"),
                    downPaymentMinor = po.optLong("downPaymentMinor", 0L),
                    items = items,
                    createdAtUtc = po.optLong("createdAtUtc", System.currentTimeMillis())
                )
            )
        }

        val wpo = root.optJSONObject("weddingPlan")
        val weddingPlan = if (wpo != null) {
            val vendors = mutableListOf<WeddingVendor>()
            val vArr = wpo.optJSONArray("vendors") ?: JSONArray()
            for (i in 0 until vArr.length()) {
                val vo = vArr.optJSONObject(i) ?: continue
                vendors.add(
                    WeddingVendor(
                        id = vo.optString("id"),
                        category = vo.optString("category"),
                        vendorName = vo.optString("vendorName"),
                        contractMinor = vo.optLong("contractMinor", 0L),
                        paidMinor = vo.optLong("paidMinor", 0L),
                        status = VendorPaymentStatus.fromCode(vo.optString("status")),
                        dueLabel = vo.optString("dueLabel")
                    )
                )
            }
            WeddingPlan(
                coupleTitle = wpo.optString("coupleTitle", "Rencana Pernikahan"),
                guestCount = wpo.optInt("guestCount", 200),
                cateringPerPaxMinor = wpo.optLong("cateringPerPaxMinor", 120_000L),
                totalBudgetTargetMinor = wpo.optLong("totalBudgetTargetMinor", 100_000_000L),
                vendors = vendors
            )
        } else {
            WeddingPlan()
        }

        return LabStoreData(goals = goals, projects = projects, weddingPlan = weddingPlan)
    }
}
