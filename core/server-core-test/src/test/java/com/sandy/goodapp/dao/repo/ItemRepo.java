package com.sandy.goodapp.dao.repo;

import com.sandy.goodapp.dao.Item;
import org.springframework.data.repository.CrudRepository;

public interface ItemRepo extends CrudRepository<Item, Integer> {}
