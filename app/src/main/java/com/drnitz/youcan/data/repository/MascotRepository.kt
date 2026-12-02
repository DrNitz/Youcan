package com.drnitz.youcan.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.drnitz.youcan.R
import com.drnitz.youcan.data.local.dao.MascotDao
import com.drnitz.youcan.data.local.entity.MascotEntity
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.domain.model.MascotCustomMessageCodec
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotPrebuiltAssets
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MascotRepository(
    private val context: Context,
    private val mascotDao: MascotDao,
    private val preferences: AppPreferences
) {
    private val seedMutex = Mutex()
    private val mascotDir: File
        get() = File(context.filesDir, "mascots").apply { if (!exists()) mkdirs() }

    fun observeAllMascots(): Flow<List<MascotItem>> =
        mascotDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    fun observeActiveMascot(): Flow<MascotItem> =
        combine(
            mascotDao.observeAll(),
            preferences.userPreferencesFlow
        ) { entities, prefs ->
            val items = entities.map { it.toDomain() }
            items.find { it.id == prefs.selectedMascotId }
                ?: items.firstOrNull { it.isPrebuilt }
                ?: defaultPrebuiltMascot()
        }

    suspend fun ensurePrebuiltSeeded(): MascotItem = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            val all = mascotDao.getAllSync()
            val existingCoach = all.firstOrNull { it.isPrebuilt && it.imagePath != MascotPrebuiltAssets.CAT_URI }
            val coachId = if (existingCoach != null) {
                existingCoach.id
            } else {
                mascotDao.insert(
                    MascotEntity(
                        id = 1L,
                        name = "Dr. Focus",
                        relationshipId = MascotRelationship.PREBUILT.id,
                        toneId = MascotTone.WARM.id,
                        customLine = "",
                        imagePath = null,
                        thumbPath = null,
                        isPrebuilt = true,
                        stickerOutlineEnabled = false,
                        createdAtMillis = 0L
                    )
                )
            }

            val existingCat = all.firstOrNull { it.isPrebuilt && it.imagePath == MascotPrebuiltAssets.CAT_URI }
            val legacyCatPresets = setOf(
                "Paws off {app}! Wrap up {topic} so we can chill later.",
                "Hey! Eyes back on {topic}. {app} can wait.",
                "Finish {topic} first, treats and playtime after!"
            )
            val catEntity = if (existingCat != null) {
                if (existingCat.customLine.trim() in legacyCatPresets) {
                    val cleanedCat = existingCat.copy(customLine = "")
                    mascotDao.update(cleanedCat)
                    cleanedCat
                } else {
                    existingCat
                }
            } else {
                val seededCat = MascotEntity(
                    name = "Mochi",
                    relationshipId = MascotRelationship.PET.id,
                    toneId = MascotTone.PLAYFUL.id,
                    customLine = "",
                    imagePath = MascotPrebuiltAssets.CAT_URI,
                    thumbPath = MascotPrebuiltAssets.CAT_URI,
                    isPrebuilt = true,
                    stickerOutlineEnabled = false,
                    createdAtMillis = 1L
                )
                val newCatId = mascotDao.insert(seededCat)
                // First time Mochi is added, activate it if user hasn't picked a custom mascot yet
                val prefs = preferences.userPreferencesFlow.first()
                if (prefs.selectedMascotId <= 1L) {
                    preferences.setSelectedMascotId(newCatId)
                }
                seededCat.copy(id = newCatId)
            }

            val prefs = preferences.userPreferencesFlow.first()
            if (prefs.selectedMascotId <= 0L) {
                preferences.setSelectedMascotId(catEntity.id.coerceAtLeast(coachId))
            }
            catEntity.toDomain()
        }
    }

    suspend fun getActiveMascotSync(): MascotItem = withContext(Dispatchers.IO) {
        ensurePrebuiltSeeded()
        val prefs = preferences.userPreferencesFlow.first()
        val entity = mascotDao.getByIdSync(prefs.selectedMascotId)
            ?: mascotDao.getPrebuiltSync()
        entity?.toDomain() ?: defaultPrebuiltMascot()
    }

    suspend fun selectMascot(id: Long) {
        preferences.setSelectedMascotId(id)
    }

    suspend fun createCustomMascot(
        name: String,
        relationship: MascotRelationship,
        tone: MascotTone,
        customMessages: List<String>,
        fullBitmap: Bitmap,
        thumbBitmap: Bitmap,
        stickerOutlineEnabled: Boolean
    ): MascotItem = withContext(Dispatchers.IO) {
        val stamp = System.currentTimeMillis()
        val fullFile = File(mascotDir, "mascot_${stamp}_full.png")
        val thumbFile = File(mascotDir, "mascot_${stamp}_thumb.png")

        FileOutputStream(fullFile).use { out ->
            fullBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        FileOutputStream(thumbFile).use { out ->
            thumbBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val encodedCustom = MascotCustomMessageCodec.encode(customMessages)
        val entity = MascotEntity(
            name = name.trim().ifEmpty { relationship.defaultName },
            relationshipId = relationship.id,
            toneId = tone.id,
            customLine = encodedCustom,
            imagePath = fullFile.absolutePath,
            thumbPath = thumbFile.absolutePath,
            isPrebuilt = false,
            stickerOutlineEnabled = stickerOutlineEnabled,
            createdAtMillis = stamp
        )
        val newId = mascotDao.insert(entity)
        preferences.setSelectedMascotId(newId)
        entity.copy(id = newId).toDomain()
    }

    suspend fun updateMascotMetadata(
        id: Long,
        name: String,
        relationship: MascotRelationship,
        tone: MascotTone,
        customMessages: List<String>
    ) = withContext(Dispatchers.IO) {
        val existing = mascotDao.getByIdSync(id) ?: return@withContext
        mascotDao.update(
            existing.copy(
                name = name.trim().ifEmpty { existing.name },
                relationshipId = if (existing.isPrebuilt) existing.relationshipId else relationship.id,
                toneId = tone.id,
                customLine = MascotCustomMessageCodec.encode(customMessages)
            )
        )
    }

    suspend fun deleteMascot(id: Long) = withContext(Dispatchers.IO) {
        val entity = mascotDao.getByIdSync(id) ?: return@withContext
        if (entity.isPrebuilt) return@withContext
        entity.imagePath?.let { runCatching { File(it).delete() } }
        entity.thumbPath?.let { runCatching { File(it).delete() } }
        mascotDao.delete(entity)

        val prefs = preferences.userPreferencesFlow.first()
        if (prefs.selectedMascotId == id) {
            val prebuilt = ensurePrebuiltSeeded()
            preferences.setSelectedMascotId(prebuilt.id)
        }
    }

    fun loadNotificationThumbnailSync(mascot: MascotItem): Bitmap? {
        return runCatching {
            val path = mascot.thumbPath ?: mascot.imagePath
            val raw = when {
                mascot.imagePath == MascotPrebuiltAssets.CAT_URI ->
                    BitmapFactory.decodeResource(context.resources, R.drawable.mascot_prebuilt_cat)
                !path.isNullOrBlank() && !path.startsWith("prebuilt://") && File(path).exists() ->
                    BitmapFactory.decodeFile(path)
                else ->
                    BitmapFactory.decodeResource(context.resources, R.drawable.mascot_prebuilt_coach)
            } ?: return@runCatching null

            if (raw.width <= 128 && raw.height <= 128) raw
            else Bitmap.createScaledBitmap(raw, 128, 128, true).also {
                if (it !== raw) raw.recycle()
            }
        }.getOrNull()
    }

    companion object {
        fun defaultPrebuiltMascot(): MascotItem = MascotItem(
            id = 1L,
            name = "Dr. Focus",
            relationship = MascotRelationship.PREBUILT,
            tone = MascotTone.WARM,
            customLine = "",
            imagePath = null,
            thumbPath = null,
            isPrebuilt = true,
            stickerOutlineEnabled = false,
            createdAtMillis = 0L
        )

        fun defaultPrebuiltCatMascot(): MascotItem = MascotItem(
            id = 2L,
            name = "Mochi",
            relationship = MascotRelationship.PET,
            tone = MascotTone.PLAYFUL,
            customLine = "",
            imagePath = MascotPrebuiltAssets.CAT_URI,
            thumbPath = MascotPrebuiltAssets.CAT_URI,
            isPrebuilt = true,
            stickerOutlineEnabled = false,
            createdAtMillis = 1L
        )
    }
}

private fun MascotEntity.toDomain(): MascotItem = MascotItem(
    id = id,
    name = name,
    relationship = MascotRelationship.fromId(relationshipId),
    tone = MascotTone.fromId(toneId),
    customLine = customLine,
    customMessages = MascotCustomMessageCodec.decode(customLine),
    imagePath = imagePath,
    thumbPath = thumbPath,
    isPrebuilt = isPrebuilt,
    stickerOutlineEnabled = stickerOutlineEnabled,
    createdAtMillis = createdAtMillis
)
