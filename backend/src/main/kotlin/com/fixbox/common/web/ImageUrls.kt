package com.fixbox.common.web

/** Presigned GET URLs of an image and its thumbnail, valid 1 h (docs/api.md §3). */
data class ImageUrls(val url: String, val thumbUrl: String)
