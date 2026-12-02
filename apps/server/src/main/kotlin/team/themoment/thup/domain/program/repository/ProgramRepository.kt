package team.themoment.thup.domain.program.repository

import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import java.time.LocalDateTime

interface ProgramRepository : JpaRepository<ProgramJpaEntity, Long> {
    fun findAllByOrderByStartAtDesc(): List<ProgramJpaEntity>

    fun findAllByStartAtGreaterThanEqualOrderByStartAtAsc(
        startAt: LocalDateTime,
        limit: Limit,
    ): List<ProgramJpaEntity>
}
