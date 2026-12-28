package team.themoment.thup.domain.company.util

import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.global.util.HttpUrlValidator
import java.time.LocalDate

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
        val mouStart: LocalDate?,
        val mouEnd: LocalDate?,
    )

    fun validate(
        name: String?,
        type: CompanyType?,
        introduction: String?,
        homepageUrl: String?,
        mouStart: LocalDate?,
        mouEnd: LocalDate?,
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
        validateMouPeriod(type, mouStart, mouEnd)
        return ValidInput(trimmedName, type, trimmedIntroduction, trimmedUrl, mouStart, mouEnd)
    }

    private fun validateMouPeriod(
        type: CompanyType,
        mouStart: LocalDate?,
        mouEnd: LocalDate?,
    ) {
        if (type != CompanyType.MOU) {
            if (mouStart != null || mouEnd != null) {
                throw ExpectedException("협약 기간은 MOU 기업만 입력할 수 있습니다.", HttpStatus.BAD_REQUEST)
            }
            return
        }
        if (mouStart == null || mouEnd == null) {
            throw ExpectedException("MOU 기업은 협약 시작일과 종료일을 모두 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (mouEnd.isBefore(mouStart)) {
            throw ExpectedException("협약 종료일은 시작일보다 빠를 수 없습니다.", HttpStatus.BAD_REQUEST)
        }
    }
}
