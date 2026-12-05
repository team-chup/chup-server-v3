package team.themoment.thup.domain.program.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity

interface ProgramApplicationRepository : JpaRepository<ProgramApplicationJpaEntity, Long> {
    fun existsByProgramIdAndUserId(
        programId: Long,
        userId: Long,
    ): Boolean

    fun findByProgramIdAndUserId(
        programId: Long,
        userId: Long,
    ): ProgramApplicationJpaEntity?

    @Query(
        "select pa.program.id from ProgramApplicationJpaEntity pa " +
            "where pa.user.id = :userId and pa.program.id in :programIds",
    )
    fun findProgramIdsByUserIdAndProgramIdIn(
        @Param("userId") userId: Long,
        @Param("programIds") programIds: List<Long>,
    ): List<Long>

    @Query(
        "select pa from ProgramApplicationJpaEntity pa join fetch pa.user " +
            "where pa.program.id = :programId order by pa.appliedAt asc",
    )
    fun findAllWithUserByProgramId(
        @Param("programId") programId: Long,
    ): List<ProgramApplicationJpaEntity>

    @Modifying
    @Query("delete from ProgramApplicationJpaEntity pa where pa.program.id = :programId")
    fun deleteAllByProgramId(
        @Param("programId") programId: Long,
    )
}
