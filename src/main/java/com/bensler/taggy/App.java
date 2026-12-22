package com.bensler.taggy;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import javax.swing.JFrame;
import javax.swing.UIManager;

import com.bensler.decaf.util.entity.Entity;
import com.bensler.decaf.util.prefs.PrefKey;
import com.bensler.decaf.util.prefs.PrefsStorage;
import com.bensler.taggy.imprt.ImportController;
import com.bensler.taggy.imprt.Thumbnailer;
import com.bensler.taggy.persist.Tag;
import com.bensler.taggy.persist.app.PhotoDbMapper;
import com.bensler.taggy.persist.app.TagDbMapper;
import com.bensler.taggy.persist.app.ThumbnailDbMapper;
import com.bensler.taggy.persist.base.DbAccess;
import com.bensler.taggy.persist.base.DbConnector;
import com.bensler.taggy.persist.base.DbMapper;
import com.bensler.taggy.persist.base.DbMapper.Scope;
import com.bensler.taggy.persist.base.DbSetup;
import com.bensler.taggy.persist.base.SqliteDbConnector;
import com.bensler.taggy.ui.BlobController;
import com.bensler.taggy.ui.MainFrame;
import com.bensler.taggy.ui.ResizeThread;
import com.bensler.taggy.ui.TagsUiController;
import com.jgoodies.looks.plastic.Plastic3DLookAndFeel;
import com.jgoodies.looks.plastic.theme.DesertYellow;

public class App {

  public static final PrefKey PREFS_APP_ROOT = new PrefKey(PrefKey.ROOT, "taggy");

  private static final int[] FOLDER_PATTERN = new int[] {1, 1};

  private static App app_;

  public static void main(String[] args) throws Exception {
    (app_ = new App()).run();
  }

  public static int[] getFolderPattern() {
    return Arrays.copyOf(FOLDER_PATTERN, FOLDER_PATTERN.length);
  }

  public static File getBaseDir() {
    return new File(System.getProperty("user.home"), ".taggy");
  }

  public static File getDataDir() {
    return new File(getBaseDir(), "data");
  }

  public static App getApp() {
    return app_;
  }

  private final ZombieBox zombieBox_;
  private final DbConnector db_;
  private final PrefsStorage prefs_;
  private final BlobController blobCtrl_;
  private final TagsUiController tagCtrl_;
  private final DbAccess dbAccess_;
  private final ImportController importCtrl_;
  private final Thumbnailer thumbnailer_;
  private final ResizeThread resizeThread_;
  private final MainFrame mainFrame_;

  private final Map<Class<?>, Map<EntityChangeListener<?>, Object>> entityChangeListeners_;

  private App() throws Exception {
    Plastic3DLookAndFeel.setCurrentTheme(new DesertYellow());
    UIManager.setLookAndFeel(new Plastic3DLookAndFeel());

    final File dataDir = getDataDir();
    entityChangeListeners_ = new HashMap<>();
    zombieBox_ = new ZombieBox();
    db_ = new SqliteDbConnector(dataDir, "taggy.sqlite.db");
    db_.performFlywayMigration();
    dbAccess_ = new DbAccess(db_.getConnection());
    final DbSetup dbSetup = dbAccess_.getDbSetup();
    final DbMapper<Tag> tagDbMapper = dbAccess_.registerMapper(new TagDbMapper(dbAccess_, dbSetup), true);
    final ThumbnailDbMapper thumbnailMapper = dbAccess_.registerMapper(new ThumbnailDbMapper(dbAccess_, dbSetup), false);
    final PhotoDbMapper photoDbMapper = dbAccess_.registerMapper(new PhotoDbMapper(thumbnailMapper, dbAccess_, dbSetup), true);
    dbSetup.registerRelationshipTypes(List.of(PhotoDbMapper.R_TAG_IMAGE));

    prefs_ = new PrefsStorage(new File(getBaseDir(), "prefs.xml"));
    blobCtrl_ = new BlobController(photoDbMapper, dataDir, FOLDER_PATTERN);
    tagCtrl_ = new TagsUiController(tagDbMapper, this);
    importCtrl_ = new ImportController(getBaseDir());
    thumbnailer_ = new Thumbnailer(dataDir);
    resizeThread_ = new ResizeThread();
    mainFrame_ = new MainFrame(this);
  }

  public BlobController getBlobCtrl() {
    return blobCtrl_;
  }

  public TagsUiController getTagCtrl() {
    return tagCtrl_;
  }

  public DbAccess getDbAccess() {
    return dbAccess_;
  }

  public Thumbnailer getThumbnailer() {
    return thumbnailer_;
  }

  public ResizeThread getResizeThread() {
    return resizeThread_;
  }

  public ImportController getImportCtrl() {
    return importCtrl_;
  }

  public MainFrame getMainFrame() {
    return mainFrame_;
  }

  public JFrame getMainFrameFrame() {
    return mainFrame_.getFrame();
  }

  public PrefsStorage getPrefs() {
    return prefs_;
  }

  public void run() {
    mainFrame_.show();
  }

  /**
   * Keeps <code>value</code> alive as long as <code>key</code> is alive (not yet gc'ed)
   *
   * @return the <code>value</code> param
   */
  public <V> V putZombie(Object key, V value) {
    zombieBox_.put(key, value);
    return value;
  }

  public <E> void addEntityChangeListener(EntityChangeListener<E> listener, Class<E> clazz) {
    entityChangeListeners_.computeIfAbsent(clazz, key -> new WeakHashMap<>()).put(listener, null);
  }

  public void entitiesCreated(Collection<?> entities) {
    entities.forEach(this::entityCreated);
  }

  public void entityCreated(Object entity) {
    fireEvent(entity, listener -> listener.entityCreated(entity));
  }

  void fireEvent(Object entity, Consumer<EntityChangeListener<Object>> fireEventFunction) {
    Optional.ofNullable(entityChangeListeners_.get(entity.getClass())).ifPresent(listeners -> listeners.keySet().forEach(listener -> {
      try {
        fireEventFunction.accept((EntityChangeListener<Object>)listener);
      } catch (RuntimeException re) {
        // TODO proper exception handling
        re.printStackTrace();
      }
    }));
  }

  public void entitiesChanged(Collection<?> entities) {
    entities.forEach(this::entityChanged);
  }

  public void entityChanged(Object entity) {
    fireEvent(entity, listener -> listener.entityChanged(entity));
  }

  public void entitiesRemoved(Collection<?> entities) {
    entities.forEach(this::entityRemoved);
  }

  public void entityRemoved(Object entity) {
    fireEvent(entity, listener -> listener.entityRemoved(entity));
  }

  public <E extends Entity> E storeEntity(Class<E> entityClass, E entity, Scope scope) {
    final boolean isNew = !entity.hasId();

    entity = dbAccess_.storeObject(entityClass, entity, scope);
    if (isNew) {
      entityCreated(entity);
    } else {
      entityChanged(entity);
    }
    return entity;
  }

}
