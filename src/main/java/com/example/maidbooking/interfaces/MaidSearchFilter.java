package com.example.maidbooking.interfaces;

import com.example.maidbooking.domain.Maid;

import com.example.maidbooking.service.MaidSearchCriteria;
public interface MaidSearchFilter {
    boolean matches(Maid maid, MaidSearchCriteria criteria);
}
