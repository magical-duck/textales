package org.pasttracks;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Original scalable silhouettes inspired by the Alamo, Capitol and San Jacinto Monument. */
final class TexasLandmarksView extends View {
    private final Paint paint=new Paint(3);
    TexasLandmarksView(Context context) {
        super(context);
        setContentDescription("Texas landmarks: the Alamo, Texas State Capitol, and San Jacinto Monument");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    private void box(Canvas c,float l,float t,float r,float b,int color) {paint.setColor(color); c.drawRect(l,t,r,b,paint);}
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); c.save(); c.scale(getWidth()/360f,getHeight()/132f);
        int white=Color.rgb(246,244,235), blue=Color.rgb(18,48,86), red=Color.rgb(192,43,57);
        box(c,0,0,360,132,blue);
        paint.setColor(white); paint.setTextSize(20); c.drawText("★",17,27,paint);
        // Alamo's stepped parapet and curved central facade.
        box(c,20,75,122,111,white); box(c,38,65,104,111,white); box(c,48,58,94,80,white);
        paint.setColor(white); c.drawOval(54,47,88,72,paint);
        paint.setColor(blue); c.drawRoundRect(63,84,79,113,8,8,paint);
        // Capitol dome, lantern, wings and colonnade.
        box(c,147,83,263,111,white); box(c,176,66,234,111,white);
        paint.setColor(white); c.drawArc(181,36,229,83,180,180,true,paint);
        box(c,201,27,209,44,white); box(c,204,20,206,29,white);
        for(int x=184;x<230;x+=12) box(c,x,84,x+5,105,blue);
        // San Jacinto's slender shaft and star crown.
        box(c,296,104,336,111,white); box(c,306,95,326,105,white);
        Path tower=new Path(); tower.moveTo(310,96); tower.lineTo(313,38); tower.lineTo(319,38); tower.lineTo(322,96); tower.close();
        paint.setColor(white); c.drawPath(tower,paint); paint.setTextSize(22); c.drawText("★",306,37,paint);
        box(c,0,119,180,124,white); box(c,180,119,360,124,red);
        c.restore();
    }
}
