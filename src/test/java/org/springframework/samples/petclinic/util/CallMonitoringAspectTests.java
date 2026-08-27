package org.springframework.samples.petclinic.util;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Tests for {@link CallMonitoringAspect}.
 */
@ExtendWith(MockitoExtension.class)
class CallMonitoringAspectTests {

    @Mock
    private ProceedingJoinPoint joinPoint;

    private CallMonitoringAspect aspect;

    @BeforeEach
    void setup() {
        aspect = new CallMonitoringAspect();
    }

    @Test
    void shouldReturnTargetResultAndCountCalls() throws Throwable {
        given(joinPoint.proceed()).willReturn("result");

        assertThat(aspect.invoke(joinPoint)).isEqualTo("result");
        assertThat(aspect.invoke(joinPoint)).isEqualTo("result");

        verify(joinPoint, times(2)).proceed();
        assertThat(aspect.getCallCount()).isEqualTo(2);
    }

    @Test
    void shouldNotMonitorWhenDisabled() throws Throwable {
        given(joinPoint.proceed()).willReturn("result");
        aspect.setEnabled(false);

        assertThat(aspect.isEnabled()).isFalse();
        assertThat(aspect.invoke(joinPoint)).isEqualTo("result");
        assertThat(aspect.getCallCount()).isZero();
        assertThat(aspect.getCallTime()).isZero();
    }

    @Test
    void shouldCountCallAndPropagateExceptionFromTarget() throws Throwable {
        willThrow(new IllegalStateException("boom")).given(joinPoint).proceed();

        assertThatExceptionOfType(IllegalStateException.class)
            .isThrownBy(() -> aspect.invoke(joinPoint))
            .withMessage("boom");
        assertThat(aspect.getCallCount()).isEqualTo(1);
    }

    @Test
    void shouldReportAverageCallTime() throws Throwable {
        given(joinPoint.proceed()).willAnswer(invocation -> {
            Thread.sleep(60);
            return null;
        });

        assertThat(aspect.getCallTime()).isZero();
        aspect.invoke(joinPoint);

        assertThat(aspect.getCallTime()).isGreaterThanOrEqualTo(30);
    }

    @Test
    void resetShouldClearCollectedStatistics() throws Throwable {
        given(joinPoint.proceed()).willReturn("result");
        aspect.invoke(joinPoint);

        aspect.reset();

        assertThat(aspect.getCallCount()).isZero();
        assertThat(aspect.getCallTime()).isZero();
    }

    @Test
    void shouldStillDelegateAfterBeingReEnabled() throws Throwable {
        given(joinPoint.proceed()).willReturn("result");
        aspect.setEnabled(false);
        aspect.invoke(joinPoint);
        verify(joinPoint, times(1)).proceed();
        assertThat(aspect.getCallCount()).isZero();

        aspect.setEnabled(true);
        aspect.invoke(joinPoint);

        assertThat(aspect.isEnabled()).isTrue();
        assertThat(aspect.getCallCount()).isEqualTo(1);
        verify(joinPoint, times(2)).proceed();
    }

}
