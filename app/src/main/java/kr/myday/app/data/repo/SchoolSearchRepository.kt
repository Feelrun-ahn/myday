package kr.myday.app.data.repo

import kr.myday.app.data.neis.NeisService
import kr.myday.app.domain.model.School
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SchoolSearchRepository @Inject constructor(
    private val neis: NeisService,
) {
    suspend fun search(name: String): List<School> {
        if (name.isBlank()) return emptyList()
        return neis.rows(
            path = "schoolInfo",
            params = mapOf("SCHUL_NM" to name),
            pSize = 20,
        ).map { r ->
            School(
                officeCode = r.optString("ATPT_OFCDC_SC_CODE"),
                schoolCode = r.optString("SD_SCHUL_CODE"),
                name = r.optString("SCHUL_NM"),
                kind = r.optString("SCHUL_KND_SC_NM"),
                address = r.optString("ORG_RDNMA"),
            )
        }
    }
}
