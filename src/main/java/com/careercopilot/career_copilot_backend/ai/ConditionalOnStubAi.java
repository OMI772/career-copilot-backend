package com.careercopilot.career_copilot_backend.ai;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

/** Create this bean only when no LLM is configured (copilot.ai.provider = "stub", the default). */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ConditionalOnExpression("'${copilot.ai.provider:stub}' == 'stub'")
public @interface ConditionalOnStubAi {
}
