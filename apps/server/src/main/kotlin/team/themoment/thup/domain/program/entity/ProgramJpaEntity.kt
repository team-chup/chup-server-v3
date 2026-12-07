package team.themoment.thup.domain.program.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.hibernate.annotations.CreationTimestamp
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import java.time.LocalDateTime

/**
 * 교내 취업 프로그램(특강, 모의면접 등).
 * 신청 인원(enrolledCount)은 확정된 신청 수다. 선착순은 신청 즉시, 검토 후 선발은 관리자가 확정할 때 늘어난다.
 * 목록 조회마다 신청 내역을 세지 않도록 따로 들고 있다.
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
    @Column(name = "selection_type", nullable = false, length = 20)
    var selectionType: ProgramSelectionType,
    enrolledCount: Int = 0,
    status: ProgramStatus = ProgramStatus.OPEN,
) {
    @Column(name = "enrolled_count", nullable = false)
    var enrolledCount: Int = enrolledCount
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    var status: ProgramStatus = status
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
    ) {
        this.title = title
        this.startAt = startAt
        this.capacity = capacity
    }

    /**
     * 확정된 신청 1건을 정원에 반영한다.
     * 신청, 관리자 직접 추가, 선발 확정처럼 인원을 늘리는 경로가 여럿이라 정원 확인을 여기서 함께 한다.
     */
    fun enroll() {
        if (isFull) {
            throw ExpectedException("정원이 마감된 프로그램입니다.", HttpStatus.CONFLICT)
        }
        enrolledCount += 1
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
