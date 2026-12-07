package team.themoment.thup.domain.company.util

import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.global.util.HttpUrlValidator

/**
 * 기업 등록·수정 요청 값을 검증한다.
 * 요청 DTO 필드가 모두 nullable이라 누락 값도 여기서 400으로 거르고, 빈 소개·홈페이지는 null로 정리한다.
 */
object CompanyInputValidator {
    const val MAX_NAME_LENGTH = 100
    const val MAX_INTRODUCTION_LENGTH = 2000
    const val MAX_URL_LENGTH = 500

    data class ValidInput(
        val name: String,
        val type: CompanyType,
        val introduction: String?,
        val homepageUrl: String?,
    )

    fun validate(
        name: String?,
        type: CompanyType?,
        introduction: String?,
        homepageUrl: String?,
    ): ValidInput {
        val trimmedName = name?.trim()
        if (trimmedName.isNullOrEmpty()) {
            throw ExpectedException("기업명을 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (trimmedName.length > MAX_NAME_LENGTH) {
            throw ExpectedException("기업명은 ${MAX_NAME_LENGTH}자 이하로 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (type == null) {
            throw ExpectedException("기업 유형을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val trimmedIntroduction = introduction?.trim()?.ifEmpty { null }
        if (trimmedIntroduction != null && trimmedIntroduction.length > MAX_INTRODUCTION_LENGTH) {
            throw ExpectedException("기업 소개는 ${MAX_INTRODUCTION_LENGTH}자 이하로 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val trimmedUrl = homepageUrl?.trim()?.ifEmpty { null }
        if (trimmedUrl != null && (trimmedUrl.length > MAX_URL_LENGTH || !HttpUrlValidator.isHttpUrl(trimmedUrl))) {
            throw ExpectedException("홈페이지는 ${MAX_URL_LENGTH}자 이하의 http(s) 주소여야 합니다.", HttpStatus.BAD_REQUEST)
        }
        return ValidInput(trimmedName, type, trimmedIntroduction, trimmedUrl)
    }
}
