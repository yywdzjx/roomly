package com.roomly.room;

import com.roomly.room.dto.RoomRequest;
import com.roomly.room.dto.RoomResponse;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class RoomService {

    private final RoomRepository roomRepository;

    public RoomService(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    public List<RoomResponse> list(boolean includeInactive) {
        List<Room> rooms = includeInactive
                ? roomRepository.findAll(Sort.by("id"))
                : roomRepository.findByActiveTrueOrderByIdAsc();
        return rooms.stream()
                .map(RoomResponse::from)
                .toList();
    }

    public RoomResponse get(Long id) {
        return roomRepository.findById(id)
                .map(RoomResponse::from)
                .orElseThrow(RoomNotFoundException::new);
    }

    public RoomResponse create(RoomRequest request) {
        if (roomRepository.existsByName(request.name())) {
            throw new RoomNameDuplicateException();
        }
        Room room = Room.create(
                request.name(),
                request.capacity(),
                request.location(),
                request.description());
        return RoomResponse.from(roomRepository.save(room));
    }

    public RoomResponse update(Long id, RoomRequest request) {
        Room room = roomRepository.findById(id).orElseThrow(RoomNotFoundException::new);
        if (roomRepository.existsByNameAndIdNot(request.name(), id)) {
            throw new RoomNameDuplicateException();
        }
        room.update(
                request.name(),
                request.capacity(),
                request.location(),
                request.description());
        return RoomResponse.from(roomRepository.save(room));
    }

    public RoomResponse deactivate(Long id) {
        Room room = roomRepository.findById(id).orElseThrow(RoomNotFoundException::new);
        room.deactivate();
        return RoomResponse.from(roomRepository.save(room));
    }

    public RoomResponse activate(Long id) {
        Room room = roomRepository.findById(id).orElseThrow(RoomNotFoundException::new);
        room.activate();
        return RoomResponse.from(roomRepository.save(room));
    }
}
