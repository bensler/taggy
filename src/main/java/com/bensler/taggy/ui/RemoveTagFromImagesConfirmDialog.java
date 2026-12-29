package com.bensler.taggy.ui;

import static com.bensler.decaf.swing.awt.OverlayIcon.Alignment2D.S;
import static com.bensler.decaf.swing.awt.OverlayIcon.Alignment2D.SE;
import static com.bensler.taggy.App.getApp;
import static com.bensler.taggy.ui.Icons.IMAGES_48;
import static com.bensler.taggy.ui.Icons.IMAGE_48;
import static com.bensler.taggy.ui.Icons.TAG_36;
import static com.bensler.taggy.ui.Icons.X_20;

import java.util.List;

import com.bensler.decaf.swing.awt.OverlayIcon;
import com.bensler.decaf.swing.awt.OverlayIcon.Overlay;
import com.bensler.decaf.swing.dialog.BasicContentPanel;
import com.bensler.decaf.swing.dialog.DialogAppearance;
import com.bensler.decaf.swing.dialog.WindowPrefsPersister;
import com.bensler.decaf.util.prefs.PrefKey;
import com.bensler.decaf.util.prefs.PrefPersisterImpl;
import com.bensler.taggy.App;
import com.bensler.taggy.persist.Photo;
import com.bensler.taggy.ui.ThumbnailOverviewPanel.ScrollingPolicy;
import com.jgoodies.forms.layout.CellConstraints;
import com.jgoodies.forms.layout.FormLayout;

public class RemoveTagFromImagesConfirmDialog extends BasicContentPanel<List<Photo>, List<Photo>> {

  private final ThumbnailOverviewPanel thumbs_;

  public RemoveTagFromImagesConfirmDialog(int imageCount, String tagPathStr) {
    super((imageCount > 1)
      ? new DialogAppearance(
        new OverlayIcon(IMAGES_48, new Overlay(TAG_36, SE), new Overlay(X_20, S)),
        "Confirmation: Remove Tag from Images", "Do you really want to remove tag '%s' from these images?".formatted(tagPathStr)
      )
      : new DialogAppearance(
        new OverlayIcon(IMAGE_48, new Overlay(TAG_36, SE), new Overlay(X_20, S)),
        "Confirmation: Remove Tag from Image", "Do you really want to remove tag '%s' from this image?".formatted(tagPathStr)
      ),
      new FormLayout("f:p:g", "f:p:g")
    );
    thumbs_ = new ThumbnailOverviewPanel(ScrollingPolicy.SCROLL_VERTICALLY);
    add(thumbs_.getScrollPane(), new CellConstraints(1, 1));
  }

  @Override
  protected void contextSet(Context ctx) {
    ctx.setPrefs(new PrefPersisterImpl(
      getApp().getPrefs(), new WindowPrefsPersister(new PrefKey(App.PREFS_APP_ROOT, getClass()), ctx_.getDialog())
    ));
    ctx_.setCancelButtonText("No");
    ctx_.setOkButtonText("Yes");
  }

  @Override
  public List<Photo> getData() {
    return inData_;
  }

  @Override
  protected void setData(List<Photo> blobs) {
    thumbs_.setData(blobs);
  }

}
