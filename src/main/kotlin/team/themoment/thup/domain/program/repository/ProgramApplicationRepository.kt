package team.themoment.thup.domain.program.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity

interface ProgramApplicationRepository : JpaRepository<ProgramApplicationJpaEntity, Long> {
    fun existsByProgramIdAndUserId(
        programId: Long,
        userId: Long,
    ): Boolean

    fun existsByProgramId(programId: Long): Boolean

    fun findByProgramIdAndUserId(
        programId: Long,
        userId: Long,
    ): ProgramApplicationJpaEntity?

    fun countByProgramId(programId: Long): Long

    fun findByProgramIdAndId(
        programId: Long,
        id: Long,
    ): ProgramApplicationJpaEntity?

    @Query(
        "select pa from ProgramApplicationJpaEntity pa " +
            "where pa.user.id = :userId and pa.program.id in :programIds",
    )
    fun findAllByUserIdAndProgramIdIn(
        @Param("userId") userId: Long,
        @Param("programIds") programIds: List<Long>,
    ): List<ProgramApplicationJpaEntity>

    @Query(
        "select pa from ProgramApplicationJpaEntity pa join fetch pa.user " +
            "where pa.program.id = :programId order by pa.appliedAt asc, pa.id asc",
    )
    fun findAllWithUserByProgramId(
        @Param("programId") programId: Long,
    ): List<ProgramApplicationJpaEntity>

    @Query(
        "select pa.program.id as programId, count(pa) as applicantCount from ProgramApplicationJpaEntity pa " +
            "where pa.program.id in :programIds group by pa.program.id",
    )
    fun countApplicantsByProgramIds(
        @Param("programIds") programIds: List<Long>,
    ): List<ApplicantCount>

    @Query(
        "select pa from ProgramApplicationJpaEntity pa join fetch pa.program p " +
            "where pa.user.id = :userId and pa.attendance is not null order by p.startAt desc, pa.id desc",
    )
    fun findAttendanceHistory(
        @Param("userId") userId: Long,
    ): List<ProgramApplicationJpaEntity>

    interface ApplicantCount {
        val programId: Long
        val applicantCount: Long
    }
}
