package com.fixbox.common.web

import org.springframework.data.domain.Page

/** Paginated list (docs/api.md §1). `page` is zero-based. */
data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Int,
)

fun <E : Any, T> Page<E>.toPageResponse(items: List<T>) = PageResponse(
    items = items,
    page = number,
    size = size,
    totalItems = totalElements,
    totalPages = totalPages,
)
