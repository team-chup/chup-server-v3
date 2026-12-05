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

    fun acceptsApplicationsAt(now: LocalDateTime): Boolean =
        status == ProgramStatus.OPEN &&
            now.isBefore(startAt) &&
            details.applicationStartAt?.isAfter(now) != true &&
            details.applicationEndAt?.isAfter(now) != false

    fun increaseEnrolledCount() {
        enrolledCount += 1
    }

    fun decreaseEnrolledCount() {
        enrolledCount = (enrolledCount - 1).coerceAtLeast(0)
    }

    fun cancel() {
        status = ProgramStatus.CANCELLED
    }
}
