package team.themoment.thup.domain.dashboard.dto.response

import com.fasterxml.jackson.annotation.JsonProperty
import team.themoment.thup.domain.company.entity.constant.CompanyType

data class RecommendedJobResDto(
    val id: Long?,
    val companyName: String,
    // 카드에 배지로 표시하는 기업 유형(MOU 등)
    val companyType: CompanyType,
    // getter가 getDDay()로 생성되어 Jackson이 "dday"로 직렬화할 수 있어 v2와 같은 키를 명시한다
    @get:JsonProperty("dDay")
    val dDay: Long,
)
