package team.themoment.thup.domain.program.repository

import jakarta.persistence.LockModeType
import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import java.time.LocalDateTime

interface ProgramRepository : JpaRepository<ProgramJpaEntity, Long> {
    fun findAllByOrderByStartAtDesc(): List<ProgramJpaEntity>

    fun findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
        status: ProgramStatus,
        startAt: LocalDateTime,
        limit: Limit,
    ): List<ProgramJpaEntity>

    // type이 null이면 유형으로 거르지 않는다
    @Query("select p from ProgramJpaEntity p where p.status <> :status and (:type is null or p.metadata.type = :type)")
    fun findAllByStatusNotAndType(
        @Param("status") status: ProgramStatus,
        @Param("type") type: ProgramType?,
    ): List<ProgramJpaEntity>

    // 신청·취소가 동시에 몰려도 정원을 넘기거나 신청 인원이 어긋나지 않도록 프로그램 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProgramJpaEntity p where p.id = :id")
    fun findByIdForUpdate(
        @Param("id") id: Long,
    ): ProgramJpaEntity?
}
