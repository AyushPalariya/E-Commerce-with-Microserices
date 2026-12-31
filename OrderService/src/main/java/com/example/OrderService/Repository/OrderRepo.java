package com.example.OrderService.Repository;

import com.example.OrderService.Entities.OrderEntity;
import com.example.OrderService.Entities.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

@Repository
public interface OrderRepo extends JpaRepository<OrderEntity,Long > {

    @Query("Select Distinct o From OrderEntity o Left Join Fetch o.items Order By o.id Desc")
    List<OrderEntity> findAllOrderWithItems();

    @Query("Select Distinct o From OrderEntity o Left Join Fetch o.items Where o.userId = :userId")
    List<OrderEntity> findOrdersByUserIdWithItems(@Param("userId") Long userId);

    Page<OrderEntity> findByUserId(Long userId, Pageable pageable);

    Page<OrderEntity> findByUserNameContainingIgnoreCaseOrUserEmailContainingIgnoreCase(
            String userName, String userEmail, Pageable pageable);

    @Query("Select o From OrderEntity o Where o.status in :statuses and o.datetime <= :expiredBefore")
    List<OrderEntity> findUnpaidOrdersExpired(@Param("statuses") List<Status> statuses,
                                             @Param("expiredBefore") LocalDateTime expiredBefore);
    @Modifying
    @Transactional
    @Query("""
        Update OrderEntity o Set o.status =:status where o.id=:id
""")
    void updateStatus(@Param("id") Long id,@Param("status") Status status);

    @Modifying
    @Transactional
    @Query("Update OrderEntity o Set o.status = :newStatus where o.id = :id and o.status in :currentStatuses")
    int updateStatusIfCurrent(@Param("id") Long id, @Param("currentStatuses") List<Status> currentStatuses,
                              @Param("newStatus") Status newStatus);
}
