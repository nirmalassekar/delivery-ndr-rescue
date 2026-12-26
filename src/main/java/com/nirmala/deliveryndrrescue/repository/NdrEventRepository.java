
package com.nirmala.deliveryndrrescue.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nirmala.deliveryndrrescue.NdrEvent;

@Repository
public interface NdrEventRepository extends JpaRepository<NdrEvent, String> {

    boolean existsByAwb(String awb);

    Optional<NdrEvent> findByAwb(String awb);

    Optional<NdrEvent> findByNdrId(String ndrId);
}
