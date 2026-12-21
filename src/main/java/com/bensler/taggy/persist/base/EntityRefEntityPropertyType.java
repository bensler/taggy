package com.bensler.taggy.persist.base;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Stream;

import com.bensler.decaf.util.entity.Entity;
import com.bensler.decaf.util.entity.EntityReference;
import com.bensler.taggy.persist.base.PersistencyBaseLayer.PropertyTable;

public class EntityRefEntityPropertyType<ET extends Entity<ET>> extends EntityPropertyType<EntityReference<ET>, Integer> {

  public static <ET extends Entity<ET>> EntityRefEntityPropertyType<ET> createEntityType(Class<ET> entityClass, boolean eager) {
    return new EntityRefEntityPropertyType<>(
      eager,
      (tableEntryCollector, javaValue) -> Stream.of(javaValue).forEach(
        tmpValue -> tableEntryCollector.accept(PersistencyBaseLayer.PROPERTY_TABLE_ENTITY, tmpValue.getId())
      ),
      dbValues -> new EntityReference<>(entityClass, convertToSingleValue(dbValues, Integer.class))
    );
  }

  private final boolean eager_;

  private EntityRefEntityPropertyType(
    boolean eager,
    BiConsumer<BiConsumer<PropertyTable<Integer>, Integer>, EntityReference<ET>> saveConverter,
    Function<List<Object>, EntityReference<ET>> loadConverter
  ) {
    super("ENTITY", saveConverter, loadConverter);
    eager_ = eager;
  }

  /** @param dbValues raw database values
   * @param refsToPreloadCollector collector of {@link EntityReference}s to preoad */
  @Override
  protected void getRefsToPreload(List<Object> dbValues, Set<EntityReference<?>> refsToPreloadCollector) {
    if (eager_ ) {
      refsToPreloadCollector.add(loadConverter_.apply(dbValues));
    }
  }

}
