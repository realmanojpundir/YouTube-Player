/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.domain.repository

import com.realmanojpundir.youtubepro.domain.model.PaginatedList
import com.realmanojpundir.youtubepro.domain.model.SearchSort
import com.realmanojpundir.youtubepro.domain.model.SearchItem
import com.realmanojpundir.youtubepro.domain.model.UploadDateFilter
import com.realmanojpundir.youtubepro.domain.model.DurationFilter
import org.schabi.newpipe.extractor.Page

interface SearchRepository {
    suspend fun search(
        query: String,
        sort: SearchSort = SearchSort.RELEVANCE,
        uploadDate: UploadDateFilter = UploadDateFilter.ALL,
        duration: DurationFilter = DurationFilter.ALL
    ): PaginatedList<SearchItem>

    suspend fun fetchNextPage(
        query: String,
        sort: SearchSort = SearchSort.RELEVANCE,
        uploadDate: UploadDateFilter = UploadDateFilter.ALL,
        duration: DurationFilter = DurationFilter.ALL,
        page: Page
    ): PaginatedList<SearchItem>

    suspend fun getSearchSuggestions(query: String): List<String>
}
