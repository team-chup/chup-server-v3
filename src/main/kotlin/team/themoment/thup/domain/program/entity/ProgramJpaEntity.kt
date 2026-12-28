package team.themoment.thup.domain.program.entity

import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.CreationTimestamp
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.constant.ProgramRecruitmentStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import java.time.LocalDateTime

/**
 * 교내 취업 프로그램(특강, 모의면접 등).
 * 확정 인원(enrolledCount)은 남은 자리 계산에 사용한다.
 */
@Entity
@Table(
    name = "tb_program",
    indexes = [Index(name = "idx_program_start_at", columnList = "start_at")],
)
class ProgramJpaEntity(
    @Column(name = "title", nullable = false, length = 100)
    var title: String,
    @Column(name = "start_at", nullable = false)
    var startAt: LocalDateTime,
    @Column(name = "capacity", nullable = false)
    var capacity: Int,
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'FIRST_COME'")
    @Column(name = "selection_type", nullable = false, length = 20)
    val selectionType: ProgramSelectionType,
    enrolledCount: Int = 0,
    status: ProgramStatus = ProgramStatus.OPEN,
    details: ProgramDetails? = null,
) {
    @Embedded
    private var metadata: ProgramDetails? = details

    val details: ProgramDetails
        get() = metadata ?: ProgramDetails()

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'OPEN'")
    @Column(name = "status", nullable = false, length = 20)
    var status: ProgramStatus = status
        protected set

    @Column(name = "enrolled_count", nullable = false)
    var enrolledCount: Int = enrolledCount
        protected set

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null
        protected set

    val remainingSeats: Int
        get() = (capacity - enrolledCount).coerceAtLeast(0)

    val isFull: Boolean
        get() = enrolledCount >= capacity

    val isCancelled: Boolean
        get() = status == ProgramStatus.CANCELLED

    fun update(
        title: String,
        startAt: LocalDateTime,
        capacity: Int,
        details: ProgramDetails,
    ) {
        this.title = title
        this.startAt = startAt
        this.capacity = capacity
        this.metadata = details
    }

    fun changeStatus(status: ProgramStatus) {
        this.status = status
    }

    // 신청 마감 시각을 따로 정하지 않았으면 프로그램 시작 전까지 신청을 받는다
    val applicationDeadline: LocalDateTime
        get() = details.applicationEndAt ?: startAt

    /**
     * 학생에게 보여 줄 모집 상태.
     * 관리자가 상태를 바꾸지 않아도 신청 마감이 지나면 마감, 프로그램이 시작하면 종료로 본다.
     * 신청 시작 전인 프로그램은 모집중으로 보되 acceptsApplicationsAt은 false다.
     * 취소된 프로그램은 학생 목록에 나오지 않으며, 신청을 받지 않도록 마감으로 본다.
     */
    fun recruitmentStatusAt(now: LocalDateTime): ProgramRecruitmentStatus =
        when {
            status == ProgramStatus.ENDED || !now.isBefore(startAt) -> ProgramRecruitmentStatus.ENDED
            status != ProgramStatus.OPEN || !now.isBefore(applicationDeadline) -> ProgramRecruitmentStatus.CLOSED
            else -> ProgramRecruitmentStatus.OPEN
        }

    fun acceptsApplicationsAt(now: LocalDateTime): Boolean =
        recruitmentStatusAt(now) == ProgramRecruitmentStatus.OPEN &&
            details.applicationStartAt?.isAfter(now) != true

    // 대상 학년을 정하지 않았으면 모든 학년이 대상이다
    fun isTargetGrade(grade: Int?): Boolean = details.targetGrades?.contains(grade) ?: true

    /**
     * 신청 취소는 신청 마감 전까지만 가능하다. 마감 일시가 없거나 시작 이후라면 시작 전까지로 본다.
     */
    fun allowsCancellationAt(now: LocalDateTime): Boolean {
        val deadline = details.applicationEndAt?.takeIf { it.isBefore(startAt) } ?: startAt
        return now.isBefore(deadline)
    }

    /**
     * 확정된 신청 1건을 정원에 반영한다.
     * 신청, 관리자 직접 추가, 선발 확정처럼 인원을 늘리는 경로가 여럿이라 정원 확인을 여기서 함께 한다.
     */
    fun enroll() {
        requireAvailableSeat()
        enrolledCount += 1
    }

    fun requireAvailableSeat() {
        if (isFull) {
            throw ExpectedException("정원이 마감된 프로그램입니다.", HttpStatus.CONFLICT)
        }
    }

    /**
     * 확정된 신청 1건을 정원에서 뺀다.
     * 0 아래로 내려가면 확정 인원 계산이 어긋난 것이므로 조용히 맞추지 않고 예외를 던진다.
     */
    fun unenroll() {
        check(enrolledCount > 0) { "확정 인원이 0인 프로그램(id=$id)의 인원을 줄이려 했습니다." }
        enrolledCount -= 1
    }

    fun cancel() {
        status = ProgramStatus.CANCELLED
    }
}
