package com.nirmala.deliveryndrrescue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nirmala.deliveryndrrescue.TimelineEvent;

public interface TimelineEventRepository extends JpaRepository<TimelineEvent, Long> {

    List<TimelineEvent> findByNdrIdOrderByCreatedAtAsc(String ndrId);
}
