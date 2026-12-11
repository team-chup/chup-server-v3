package team.themoment.thup.domain.program.entity

import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import team.themoment.thup.domain.program.entity.constant.ProgramType
import java.time.LocalDateTime

@Embeddable
class ProgramDetails(
    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 20)
    val type: ProgramType? = null,
    @Column(name = "description", length = 4000)
    val description: String? = null,
    @Column(name = "speaker", length = 100)
    val speaker: String? = null,
    @Column(name = "related_company", length = 100)
    val relatedCompany: String? = null,
    @Column(name = "location", length = 200)
    val location: String? = null,
    @Column(name = "application_start_at")
    val applicationStartAt: LocalDateTime? = null,
    @Column(name = "application_end_at")
    val applicationEndAt: LocalDateTime? = null,
    @Column(name = "target_grades", length = 5)
    @Convert(converter = ProgramTargetGradesConverter::class)
    val targetGrades: List<Int>? = null,
)

enum class ProgramAttendance {
    PRESENT,
    ABSENT,
}
