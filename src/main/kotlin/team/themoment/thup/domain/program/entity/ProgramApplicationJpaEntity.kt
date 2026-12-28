package team.themoment.thup.domain.program.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.CreationTimestamp
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.user.entity.UserJpaEntity
import java.time.LocalDateTime

@Entity
@Table(
    name = "tb_program_application",
    uniqueConstraints = [UniqueConstraint(columnNames = ["program_id", "user_id"])],
    indexes = [Index(name = "idx_program_application_user_applied", columnList = "user_id, applied_at")],
)
class ProgramApplicationJpaEntity(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", nullable = false)
    var program: ProgramJpaEntity,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    var user: UserJpaEntity,
    status: ProgramApplicationStatus,
) {
    // MySQL enum 컬럼은 ddl-auto: update로 값을 추가할 수 없어, 다른 엔티티처럼 VARCHAR로 둔다
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED'")
    var status: ProgramApplicationStatus = status
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "attendance", length = 16)
    var attendance: ProgramAttendance? = null

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @CreationTimestamp
    @Column(name = "applied_at", nullable = false, updatable = false)
    var appliedAt: LocalDateTime? = null
        protected set

    fun recordSelection(status: ProgramApplicationStatus) {
        this.status = status
    }

    fun cancel() {
        status = ProgramApplicationStatus.CANCELLED
        attendance = null
    }
}
