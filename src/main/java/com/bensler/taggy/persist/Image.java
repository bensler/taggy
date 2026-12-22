package com.bensler.taggy.persist;

import java.util.Set;

import com.bensler.decaf.util.entity.EntityReference;

public class Image extends Blob {

  public Image(Integer id, String shaSum, String type, Set<EntityReference<Tag>> tags) {
    super(id, shaSum, type, tags);
  }

}
