package com.herosheet.data.di

import com.herosheet.data.content.ContentImporter
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.repository.PackRepository
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ContentLanguage

/**
 * What the data layer offers to the app graphs, which include it (ADR-035). Room, the DAOs and DataStore stay behind it.
 * Every value is a single instance. Each platform creates its own graph with `createDataGraph(...)`.
 */
interface DataGraph {
    val settings: AppSettings
    val characters: CharacterRepository
    val content: ContentRepository
    val packs: PackRepository
    val contentImporter: ContentImporter
    val contentLanguage: ContentLanguage
}
