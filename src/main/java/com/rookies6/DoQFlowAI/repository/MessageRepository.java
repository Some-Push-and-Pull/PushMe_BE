// 소유: P4 현준
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.Message;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** 쪽지 < API 43~47 >. 목록은 상대방 이름을 같이 그리므로 상대 사용자를 함께 읽는다 */
public interface MessageRepository extends JpaRepository<Message, Long> {

	/** 받은 쪽지함 (내가 지운 것 제외, 최신순) */
	@EntityGraph(attributePaths = "sender")
	List<Message> findAllByReceiverIdAndDeletedByReceiverFalseOrderByCreatedAtDescIdDesc(Long receiverId);

	/** 보낸 쪽지함 (내가 지운 것 제외, 최신순) */
	@EntityGraph(attributePaths = "receiver")
	List<Message> findAllBySenderIdAndDeletedBySenderFalseOrderByCreatedAtDescIdDesc(Long senderId);

	/** 안 읽은 받은 쪽지 수 */
	long countByReceiverIdAndDeletedByReceiverFalseAndReadAtIsNull(Long receiverId);

	/** 단건 보기와 삭제 (권한 판정에 보낸 사람, 받은 사람이 모두 필요) */
	@EntityGraph(attributePaths = {"sender", "receiver"})
	Optional<Message> findWithUsersById(Long id);
}
