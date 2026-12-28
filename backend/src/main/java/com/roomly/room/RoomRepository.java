package com.roomly.room;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, Long> {

    List<Room> findByActiveTrueOrderByIdAsc();

    List<Room> findByActiveTrueAndCapacityGreaterThanEqualOrderByIdAsc(int minCapacity);

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);
}
