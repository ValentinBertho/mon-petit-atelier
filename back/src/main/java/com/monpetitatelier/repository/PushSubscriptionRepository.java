package com.monpetitatelier.repository;

import com.monpetitatelier.entity.PushSubscription;
import com.monpetitatelier.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, UUID> {

    List<PushSubscription> findByUser(User user);

    void deleteByEndpoint(String endpoint);

    @Query("SELECT ps FROM PushSubscription ps WHERE ps.user.garage.id = :garageId")
    List<PushSubscription> findByGarageId(@Param("garageId") UUID garageId);
}
