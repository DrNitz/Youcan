package com.drnitz.youcan.data.repository

import com.drnitz.youcan.data.local.dao.FavoriteQuoteDao
import com.drnitz.youcan.data.local.dao.UserMantraDao
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import kotlinx.coroutines.flow.Flow

class QuoteRepository(
    private val favoriteQuoteDao: FavoriteQuoteDao,
    private val userMantraDao: UserMantraDao
) {
    fun getAllFavorites(): Flow<List<FavoriteQuoteEntity>> = favoriteQuoteDao.getAllFavorites()

    suspend fun isFavorited(text: String, author: String): Boolean =
        favoriteQuoteDao.isFavorited(text, author)

    fun isFavoritedFlow(text: String, author: String): Flow<Boolean> =
        favoriteQuoteDao.isFavoritedFlow(text, author)

    suspend fun toggleFavorite(text: String, author: String, category: String = "GENERAL"): Boolean {
        val favorited = favoriteQuoteDao.isFavorited(text, author)
        val result = if (favorited) {
            favoriteQuoteDao.deleteByTextAndAuthor(text, author)
            false
        } else {
            favoriteQuoteDao.insertFavorite(
                FavoriteQuoteEntity(
                    quoteText = text,
                    author = author,
                    category = category
                )
            )
            true
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateQuoteWidgets(com.drnitz.youcan.YoucanApplication.instance) }
        return result
    }

    suspend fun removeFavorite(entity: FavoriteQuoteEntity) {
        favoriteQuoteDao.deleteFavorite(entity)
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateQuoteWidgets(com.drnitz.youcan.YoucanApplication.instance) }
    }

    fun getAllMantras(): Flow<List<UserMantraEntity>> = userMantraDao.getAllMantras()

    fun getActiveMantras(): Flow<List<UserMantraEntity>> = userMantraDao.getActiveMantras()

    suspend fun addMantra(text: String): Long {
        if (text.isBlank()) return -1L
        val id = userMantraDao.insertMantra(
            UserMantraEntity(
                text = text.trim(),
                isActive = true
            )
        )
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateQuoteWidgets(com.drnitz.youcan.YoucanApplication.instance) }
        return id
    }

    suspend fun deleteMantra(mantra: UserMantraEntity) {
        userMantraDao.deleteMantra(mantra)
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateQuoteWidgets(com.drnitz.youcan.YoucanApplication.instance) }
    }

    suspend fun toggleMantra(mantra: UserMantraEntity) {
        userMantraDao.updateMantra(mantra.copy(isActive = !mantra.isActive))
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateQuoteWidgets(com.drnitz.youcan.YoucanApplication.instance) }
    }
}
