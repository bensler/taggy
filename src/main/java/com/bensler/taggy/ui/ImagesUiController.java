package com.bensler.taggy.ui;

import static com.bensler.decaf.swing.action.FilteredAction.atLeastOneFilter;
import static com.bensler.decaf.swing.awt.OverlayIcon.Alignment2D.SE;
import static com.bensler.decaf.util.function.ForEachMapperAdapter.forEachMapper;
import static com.bensler.taggy.App.getApp;
import static com.bensler.taggy.ui.Icons.EDIT_13;
import static com.bensler.taggy.ui.Icons.EDIT_30;
import static com.bensler.taggy.ui.Icons.EXPORT_FOLDER_13;
import static com.bensler.taggy.ui.Icons.EXPORT_FOLDER_30;
import static com.bensler.taggy.ui.Icons.IMAGES_48;
import static com.bensler.taggy.ui.Icons.IMAGE_13;
import static com.bensler.taggy.ui.Icons.IMAGE_48;
import static com.bensler.taggy.ui.Icons.PLUS_10;
import static com.bensler.taggy.ui.Icons.SLIDESHOW_13;
import static com.bensler.taggy.ui.Icons.SLIDESHOW_48;
import static com.bensler.taggy.ui.Icons.TAGS_36;
import static com.bensler.taggy.ui.Icons.TAG_SIMPLE_13;
import static com.bensler.taggy.ui.Icons.X_10;
import static com.bensler.taggy.ui.Icons.X_20;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;

import com.bensler.decaf.swing.action.Action;
import com.bensler.decaf.swing.action.ActionAppearance;
import com.bensler.decaf.swing.action.ActionGroup;
import com.bensler.decaf.swing.action.ActionStateMap;
import com.bensler.decaf.swing.action.FilteredAction;
import com.bensler.decaf.swing.action.FocusedComponentActionController.Selection;
import com.bensler.decaf.swing.action.MenuItemCollector;
import com.bensler.decaf.swing.action.UiAction;
import com.bensler.decaf.swing.awt.OverlayIcon;
import com.bensler.decaf.swing.awt.OverlayIcon.Overlay;
import com.bensler.decaf.swing.dialog.ConfirmationDialog;
import com.bensler.decaf.swing.dialog.DialogAppearance;
import com.bensler.decaf.swing.dialog.OkCancelDialog;
import com.bensler.decaf.util.entity.EntityReference;
import com.bensler.decaf.util.prefs.DelegatingPrefPersister;
import com.bensler.decaf.util.prefs.PrefKey;
import com.bensler.decaf.util.prefs.PrefsStorage;
import com.bensler.decaf.util.tree.Hierarchical;
import com.bensler.taggy.App;
import com.bensler.taggy.persist.Photo;
import com.bensler.taggy.persist.Tag;
import com.bensler.taggy.persist.base.DbAccess;

public class ImagesUiController {

  public static final OverlayIcon EXPORT_ICON_48 = new OverlayIcon(IMAGE_48, new Overlay(EXPORT_FOLDER_30, SE));
  public static final OverlayIcon REMOVE_TAGS_48 = new OverlayIcon(IMAGES_48, new Overlay(TAGS_36, SE), new Overlay(X_20, SE));
  public static final OverlayIcon REMOVE_TAGS_13 = new OverlayIcon(TAG_SIMPLE_13, new Overlay(X_10, SE));

  private final BlobController blobCtrl_;
  private final JComponent dialogParentComp_;
  private final DelegatingPrefPersister lastExportFolder_;

  private final UiAction slideshowAction_;
  private final UiAction editImageTagsAction_;
  private final UiAction addImagesTagsAction_;
  private final ActionGroup removeImagesTagsAction_;
  private final UiAction exportImageAction_;
  private final UiAction deleteImageAction_;
  private final ActionGroup editImageActions_;

  public ImagesUiController(App app, JComponent dialogParentComp) {
    blobCtrl_ = app.getBlobCtrl();
    dialogParentComp_ = dialogParentComp;
    lastExportFolder_ = new DelegatingPrefPersister(new PrefKey(MainFrame.PREF_BASE_KEY, "lastExportFolder"));
    slideshowAction_ = new UiAction(
      new ActionAppearance(SLIDESHOW_13, SLIDESHOW_48, "Slide Show", "View Images in full detail"),
      FilteredAction.many(Photo.class, atLeastOneFilter(), blobs -> app.getMainFrame().getSlideshowFrame().show(blobs))
    );
    editImageTagsAction_ = new UiAction(
      new ActionAppearance(TAG_SIMPLE_13, EditImageTagsDialog.ICON, "Edit Image Tags", "Edit Tags of this Image"),
      FilteredAction.one(Photo.class, this::editTags)
    );
    addImagesTagsAction_ = new UiAction(
      new ActionAppearance(new OverlayIcon(TAG_SIMPLE_13, new Overlay(PLUS_10, SE)), AddImagesTagsDialog.ICON, "Add Image Tags", "Add Tags to several Images at once"),
      FilteredAction.many(Photo.class, atLeastOneFilter(), this::addTags)
    );
    removeImagesTagsAction_ = new RemoveImagesTagsAction();
    exportImageAction_ = new UiAction(
      new ActionAppearance(EXPORT_FOLDER_13, EXPORT_ICON_48, "Export Image", "Export Image to local filesystem"),

      FilteredAction.one(Photo.class, this::exportBlobUi)
    );
    deleteImageAction_ = new UiAction(
      new ActionAppearance(new OverlayIcon(IMAGE_13, new Overlay(X_10, SE)), null, "Delete Image(s)", "Remove currently selected Image(s)"),
      FilteredAction.many(Photo.class, atLeastOneFilter(), this::deleteImagesConfirm)
    );
    editImageActions_ = new ActionGroup(
      new ActionAppearance(
        new OverlayIcon(IMAGE_13, new Overlay(EDIT_13, SE)),
        new OverlayIcon(IMAGE_48, new Overlay(EDIT_30, SE)),
        null, "Edit Images"
      ),
      createAction(Icons.ROTATE_R_13, "Rotate Clockwise", 1),
      createAction(Icons.ROTATE_L_13, "Rotate Counterclockwise", -1)
    );
  }

  private UiAction createAction(ImageIcon icon, String menuText, int direction) {
    return new UiAction(
      new ActionAppearance(icon, null, menuText, null),
      FilteredAction.one(Photo.class, blob -> rotateBlob(blob, direction))
    );
  }

  private void rotateBlob(Photo blob, int direction) {
    try {
      blobCtrl_.rotateBlob(blob, direction);
    } catch (IOException | SQLException e) {
      // TODO Auto-generated catch block
      e.printStackTrace();
    }
  }

  public ActionGroup getAllActions(boolean includeRemoveTagsAction) {
    return new ActionGroup(
      slideshowAction_,
      getTagsActions(includeRemoveTagsAction),
      exportImageAction_,
      editImageActions_,
      deleteImageAction_
    );
  }

  public ActionGroup getEditImageActions() {
    return editImageActions_;
  }

  public UiAction getSlideshowAction() {
    return slideshowAction_;
  }

  public ActionGroup getTagsActions(boolean includeRemoveTagsAction) {
    return new ActionGroup(includeRemoveTagsAction
      ? new Action[] {editImageTagsAction_, addImagesTagsAction_, removeImagesTagsAction_}
      : new Action[] {editImageTagsAction_, addImagesTagsAction_}
    );
  }

  public UiAction getExportImageAction() {
    return exportImageAction_;
  }

  public DelegatingPrefPersister getExportPrefPersister() {
    return lastExportFolder_;
  }

  private void deleteImagesConfirm(List<Photo> blobs) {
    new OkCancelDialog<>(dialogParentComp_, new DeleteImagesConfirmDialog(blobs.size())).show(blobs)
    .ifPresent(blobsToDelete -> blobsToDelete.stream().flatMap(List::stream).forEach(blobCtrl_::deleteBlob));
  }

  private void addTags(List<Photo> blobs) {
    new OkCancelDialog<>(dialogParentComp_, new AddImagesTagsDialog()).show(blobs, tags -> blobCtrl_.addTags(blobs, tags));
  }

  private void editTags(Photo blob) {
    new OkCancelDialog<>(dialogParentComp_, new EditImageTagsDialog()).show(blob, tags -> blobCtrl_.setTags(blob, tags));
  }

  private void exportBlobUi(Photo blob) {
    final App app = getApp();
    final PrefsStorage prefs = app.getMainFrame().getPrefStorage();
    final JFrame frame = app.getMainFrameFrame();
    final JFileChooser chooser = new JFileChooser();
    final BlobController blobCtrl = app.getBlobCtrl();
    File file = new File(
      lastExportFolder_.get(prefs).orElseGet(() -> System.getProperty("user.home")),
      blobCtrl.getTagString(blob)
    );

    chooser.setSelectedFile(file);
    if (
      (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION)
      && (
        !(file = chooser.getSelectedFile()).exists()
        || new ConfirmationDialog(new DialogAppearance(
          EXPORT_ICON_48, "Confirmation: Overwrite File",
          "File \"%s\" already exists. Do you really want to overwrite it?".formatted(file.getName())
        )).confirm(frame)
      )
    ) {
      lastExportFolder_.put(prefs, file.getParent());
      blobCtrl.export(blob, file);
    };
  }

  private class RemoveImagesTagsAction extends ActionGroup {

    public RemoveImagesTagsAction() {
      super(new ActionAppearance(
        REMOVE_TAGS_13, REMOVE_TAGS_48, "Remove Image Tags", "Remove Tags from several Images at once")
      );
    }

    @Override
    public void computeState(Selection entities, ActionStateMap target) {
      target.put(this, findCommonTags(entities.getEntities(Photo.class)).isEmpty());
    }

    private Set<EntityReference<Tag>> findCommonTags(List<Photo> photos) {
      if (photos.isEmpty()) {
        return Set.of();
      } else {
        final Set<EntityReference<Tag>> tags = new HashSet<>(photos.getFirst().getTagRefs());

        photos.stream().skip(1).forEach(photo -> tags.retainAll(photo.getTagRefs()));
        return tags;
      }
    }

    @Override
    protected MenuItemCollector addChildActions(List<? extends Action> emptyActions, MenuItemCollector collector, Supplier<List<?>> selectionSupplier, ActionStateMap states) {
      final DbAccess db = App.getApp().getDbAccess();
      final List<Photo> photos = new Selection(Photo.class, selectionSupplier.get()).getEntities(Photo.class);
      final List<Tag> commonTags = db.resolveAll(findCommonTags(photos), new ArrayList<>());
      final List<UiAction> actions = commonTags.stream().map(tag -> {
        final String tagPathStr = Hierarchical.toPath(tag).stream().map(Tag::getName).collect(Collectors.joining("/"));

        return new UiAction(
          new ActionAppearance(REMOVE_TAGS_13, null, tagPathStr, null),
          FilteredAction.many(Photo.class, _ -> true, _ -> removeTag(photos, tagPathStr, tag))
        );
      })
      .sorted(Comparator.comparing(action -> action.getAppearance().getLabel().toUpperCase()))
      .map(forEachMapper(action -> states.put(action, true)))
      .toList();

      return super.addChildActions(actions, collector, selectionSupplier, states);
    }

    private void removeTag(List<Photo> photos, String tagPathStr, Tag tag) {
      new OkCancelDialog<>(dialogParentComp_, new RemoveTagFromImagesConfirmDialog(photos.size(), tagPathStr)).show(photos)
      .ifPresent(_ -> System.out.println("remove %s from all: %s".formatted(tag, photos)));
//      .ifPresent(blobsToDelete -> blobsToDelete.stream().flatMap(List::stream).forEach(blobCtrl_::deleteBlob));

    }

  }

}
