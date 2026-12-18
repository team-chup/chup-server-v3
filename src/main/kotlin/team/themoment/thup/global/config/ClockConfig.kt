package team.themoment.thup.global.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import team.themoment.thup.global.time.AppTimeZone
import java.time.Clock

@Configuration
class ClockConfig {
    // 현재 시각에 따라 결과가 바뀌는 로직을 테스트에서 고정된 시각으로 검증할 수 있도록 주입받아 쓴다
    @Bean
    fun clock(): Clock = Clock.system(AppTimeZone.KST)
}
