package com.nirmala.deliveryndrrescue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nirmala.deliveryndrrescue.NdrChatMessage;

@Repository
public interface NdrChatMessageRepository
        extends JpaRepository<NdrChatMessage, Long> {

    List<NdrChatMessage> findByNdrIdOrderByCreatedAtAsc(String ndrId);
}