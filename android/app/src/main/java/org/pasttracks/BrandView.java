package org.pasttracks;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Resolution-independent star-and-trail logo; no bitmap or font downloads. */
final class BrandView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path star=new Path(), trail=new Path();
    private final RectF badge=new RectF(0,2,48,50);
    BrandView(Context context) {
        super(context); setContentDescription("textales logo");
        for(int i=0;i<10;i++) {
            double angle=-Math.PI/2+i*Math.PI/5; float radius=i%2==0?12:5.4f;
            float x=24+(float)Math.cos(angle)*radius,y=19+(float)Math.sin(angle)*radius;
            if(i==0) star.moveTo(x,y); else star.lineTo(x,y);
        }
        star.close(); trail.moveTo(11,46); trail.cubicTo(9,35,38,42,32,29);
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale=Math.min(getWidth()/254f,getHeight()/54f);
        canvas.save(); canvas.translate(0,(getHeight()-54*scale)/2); canvas.scale(scale,scale);
        paint.setStyle(Paint.Style.FILL); paint.setColor(Color.rgb(15,39,68)); canvas.drawRoundRect(badge,13,13,paint);
        paint.setColor(Color.WHITE); canvas.drawPath(star,paint);
        paint.setColor(Color.rgb(198,48,64)); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(5); paint.setStrokeCap(Paint.Cap.ROUND); canvas.drawPath(trail,paint);
        paint.setStyle(Paint.Style.FILL); paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); paint.setTextSize(31); paint.setColor(Color.rgb(15,39,68));
        canvas.drawText("tex",60,34,paint); float offset=paint.measureText("tex");
        paint.setColor(Color.rgb(188,39,54)); canvas.drawText("tales",60+offset,34,paint);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); paint.setTextSize(8); paint.setColor(Color.rgb(84,104,126));
        canvas.drawText("T E X A S   •   A U D I O   J O U R N E Y S",62,47,paint); canvas.restore();
    }
}
