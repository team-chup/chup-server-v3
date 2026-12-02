package team.themoment.thup.domain.job.util

import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException

/**
 * 관리자가 자유 입력하는 기업 유형(MOU 등)을 저장 가능한 형태로 정리한다.
 * 앞뒤 공백은 제거하고, 비어 있으면 배지를 표시하지 않도록 null로 저장한다.
 */
object CompanyTypeNormalizer {
    const val MAX_LENGTH = 50

    fun normalize(companyType: String?): String? {
        val trimmed = companyType?.trim()
        if (trimmed.isNullOrEmpty()) {
            return null
        }
        if (trimmed.length > MAX_LENGTH) {
            throw ExpectedException("기업 유형은 ${MAX_LENGTH}자 이하로 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        return trimmed
    }
}
