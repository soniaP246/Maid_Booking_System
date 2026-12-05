package com.example.maidbooking.interfaces;

import com.example.maidbooking.domain.BookingCommand;
import com.example.maidbooking.domain.BookingType;
import com.example.maidbooking.domain.Slot;
import java.util.List;

public interface BookingStrategy {
    BookingType type();
    List<Slot> createSlots(BookingCommand command);
}
