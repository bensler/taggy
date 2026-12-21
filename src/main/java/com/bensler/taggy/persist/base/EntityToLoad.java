package com.bensler.taggy.persist.base;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.bensler.decaf.util.entity.Entity;
import com.bensler.decaf.util.entity.EntityReference;
import com.bensler.taggy.persist.base.DbSetup.Direction;


public class EntityToLoad {

  private final Integer entityId_;
  private final EntityType<?> type_;
  private final Function<EntityReference<?>, ?> entityResolver_;
  private final Map<BoundEntityProperty, List<Object>> properties_;
  private final Map<String, String> optionalProperties_;
  private final Map<Direction, Map<EntityRelationshipType<?, ?>, List<Integer>>> relationsships;

  EntityToLoad(Integer entityId, EntityType<?> type, Function<EntityReference<?>, ?> entityResolver) {
    entityId_ = entityId;
    type_ = type;
    entityResolver_ = entityResolver;
    properties_ = new HashMap<>();
    optionalProperties_ = new HashMap<>();
    relationsships = new HashMap<>();
  }

  public Integer getEntityId() {
    return entityId_;
  }

  public EntityType<?> getType() {
    return type_;
  }

  void addValue(BoundEntityProperty property, Object value) {
    properties_.computeIfAbsent(property, lProperty -> new ArrayList<Object>()).add(value);
  }

  void addOptionalValue(String valueName, String strValue) {
    optionalProperties_.put(valueName, strValue);
  }

  void preload(Set<EntityReference<?>> refsToPreloadCollector) {
    properties_.forEach((property, dbValues) -> property.getType().getRefsToPreload(dbValues, refsToPreloadCollector));
  }

  void addRelationship(Direction direction, EntityRelationshipType<?, ?> relationType, Integer otherEntityId) {
    relationsships.computeIfAbsent(direction, _ -> new HashMap<>())
      .computeIfAbsent(relationType, _ -> new ArrayList<>())
      .add(otherEntityId);
  }

  public <T> Optional<T> getValue(EntityProperty<T> type) {
    return properties_.entrySet().stream()
      .filter(entry -> entry.getKey().is(type))
      .map(entry -> type.loadValue(entry.getValue()))
      .findFirst(); // TODO make properties optional <-> not optional
  }

  public Map<String, String> getOptionalProperties() {
    return Map.copyOf(optionalProperties_);
  }

  public <E extends Entity<E>> Set<EntityReference<E>> getRelationships(Direction direction, EntityRelationshipType<?, ?> relationshipType, Class<E> entityClass) {
    return relationsships.computeIfAbsent(direction, _ -> Map.of())
      .getOrDefault(relationshipType, List.of())
      .stream()
      .map(id -> new EntityReference<>(entityClass, id))
      .collect(Collectors.toSet());
  }

  public <E extends Entity<E>> E resolvePreloaded(EntityProperty<EntityReference<E>> property) {
    return getValue(property).get().getEntityClass().cast(entityResolver_.apply(getValue(property).get()));
  }

}