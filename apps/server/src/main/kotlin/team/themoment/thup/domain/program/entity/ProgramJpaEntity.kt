package team.themoment.thup.domain.program.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

/**
 * 교내 취업 프로그램(특강, 모의면접 등).
 * 신청 인원(enrolledCount)은 학생 신청·취소 때만 바뀐다. 목록 조회마다 신청 내역을 세지 않도록 따로 들고 있다.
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
    enrolledCount: Int = 0,
) {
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

    fun update(
        title: String,
        startAt: LocalDateTime,
        capacity: Int,
    ) {
        this.title = title
        this.startAt = startAt
        this.capacity = capacity
    }

    fun increaseEnrolledCount() {
        enrolledCount += 1
    }

    fun decreaseEnrolledCount() {
        enrolledCount = (enrolledCount - 1).coerceAtLeast(0)
    }
}
