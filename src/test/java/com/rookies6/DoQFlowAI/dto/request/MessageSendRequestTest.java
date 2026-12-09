// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

/** 쪽지 보내기 요청 < 명세 v2.19 4.6 > — 받는 사람은 receiverEmail, receiverUuid 중 정확히 하나 */
class MessageSendRequestTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void exactlyOneReceiver_passes() {
		assertThat(validator.validate(new MessageSendRequest("bob@example.com", null, "hi"))).isEmpty();
		assertThat(validator.validate(new MessageSendRequest(null, "4401c894-d021-457d-8f08-61a6ec33efb1", "hi"))).isEmpty();
	}

	@Test
	void noneOrBoth_fails() {
		assertThat(validator.validate(new MessageSendRequest(null, null, "hi"))).isNotEmpty();
		assertThat(validator.validate(new MessageSendRequest(" ", "", "hi"))).isNotEmpty();
		assertThat(validator.validate(new MessageSendRequest("bob@example.com", "4401c894-d021-457d-8f08-61a6ec33efb1", "hi"))).isNotEmpty();
	}

	@Test
	void invalidEmailOrLongUuid_fails() {
		assertThat(validator.validate(new MessageSendRequest("not-an-email", null, "hi"))).isNotEmpty();
		assertThat(validator.validate(new MessageSendRequest(null, "x".repeat(37), "hi"))).isNotEmpty();
	}
}
