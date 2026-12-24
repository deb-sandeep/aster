package com.sandy.goodapp.service;

import com.sandy.goodapp.dao.Item;
import com.sandy.goodapp.dao.repo.ItemRepo;
import org.springframework.transaction.annotation.Transactional;

public class ItemService {
    private final ItemRepo repo ;
    public ItemService( ItemRepo repo ) { this.repo = repo ; }
    @Transactional public Iterable<Item> all() { return repo.findAll() ; }
}
