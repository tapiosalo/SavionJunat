package fi.savionjunat;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.widget.RemoteViews;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

public final class TrainWidget extends AppWidgetProvider {
    private static final String REFRESH="fi.savionjunat.REFRESH";
    private static final String ALARM="fi.savionjunat.ALARM";
    private static final ExecutorService EXEC=Executors.newSingleThreadExecutor();
    private static final int LIGHT=0xFFBBC3D6, GREEN=0xFF8EE6AC, ORANGE=0xFFFFC46B, RED=0xFFFF9393;
    private static final int[][] SOUTH={{R.id.south1_time,R.id.south1_status},{R.id.south2_time,R.id.south2_status}};
    private static final int[][] NORTH={{R.id.north1_time,R.id.north1_status},{R.id.north2_time,R.id.north2_status}};
    private static final int[][][] HKI={
        {{R.id.hki_k1_time,R.id.hki_k1_status},{R.id.hki_k2_time,R.id.hki_k2_status}},
        {{R.id.hki_r1_time,R.id.hki_r1_status},{R.id.hki_r2_time,R.id.hki_r2_status}},
        {{R.id.hki_z1_time,R.id.hki_z1_status},{R.id.hki_z2_time,R.id.hki_z2_status}}};
    static int[] ids(Context c){return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,TrainWidget.class));}
    private static PendingIntent intent(Context c,String action,int request){return PendingIntent.getBroadcast(c,request,new Intent(c,TrainWidget.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void request(Context c){c.sendBroadcast(new Intent(c,TrainWidget.class).setAction(REFRESH));}
    @Override public void onReceive(Context c,Intent i){
        String action=i.getAction();
        if(REFRESH.equals(action)||ALARM.equals(action)) refresh(c); else super.onReceive(c,i);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){refresh(c);}
    @Override public void onDisabled(Context c){c.getSystemService(AlarmManager.class).cancel(intent(c,ALARM,2));}
    private void refresh(Context context){
        if(ids(context).length==0)return;
        Context c=context.getApplicationContext(); PendingResult result=goAsync();
        EXEC.execute(()->{try{update(c);}finally{try{schedule(c);}finally{result.finish();}}});
    }
    static void schedule(Context c){
        if(ids(c).length==0)return;
        AlarmManager a=c.getSystemService(AlarmManager.class);
        boolean exact=Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms();
        boolean interactive=c.getSystemService(PowerManager.class).isInteractive();
        long next=SystemClock.elapsedRealtime()+(exact&&interactive?120000:900000);
        PendingIntent p=intent(c,ALARM,2);
        try{if(exact)a.setExact(AlarmManager.ELAPSED_REALTIME,next,p);else a.set(AlarmManager.ELAPSED_REALTIME,next,p);}
        catch(SecurityException e){a.set(AlarmManager.ELAPSED_REALTIME,next,p);}
    }
    private static void update(Context c){
        android.content.SharedPreferences prefs=c.getSharedPreferences("cache",Context.MODE_PRIVATE);
        long last=prefs.getLong("last",0);String json=prefs.getString("json",null);boolean failed=false;
        TrainData.Board board=null;
        try {
            String fresh=TrainData.fetch(); board=TrainData.parse(fresh,Instant.now());
            last=System.currentTimeMillis();prefs.edit().putString("json",fresh).putLong("last",last).apply();
        }catch(Exception e){failed=true;android.util.Log.w("SavionJunat","Tiedon haku epäonnistui",e);}
        if(board==null&&json!=null&&System.currentTimeMillis()-last<=30*60000L){try{board=TrainData.parse(json,Instant.now());}catch(Exception ignored){}}
        long lastHki=prefs.getLong("last_hki",0);String jsonHki=prefs.getString("json_hki",null);boolean failedHki=false;
        Map<String,List<TrainData.Departure>> hki=null;
        try {
            String fresh=TrainData.fetch(TrainData.HKI_URL); hki=TrainData.parseHelsinki(fresh,Instant.now());
            lastHki=System.currentTimeMillis();prefs.edit().putString("json_hki",fresh).putLong("last_hki",lastHki).apply();
        }catch(Exception e){failedHki=true;android.util.Log.w("SavionJunat","Helsingin lähtöjen haku epäonnistui",e);}
        if(hki==null&&jsonHki!=null&&System.currentTimeMillis()-lastHki<=30*60000L){try{hki=TrainData.parseHelsinki(jsonHki,Instant.now());}catch(Exception ignored){}}
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.train_widget);
        v.setOnClickPendingIntent(R.id.root,intent(c,REFRESH,1));v.setOnClickPendingIntent(R.id.refresh,intent(c,REFRESH,1));
        String updated=last==0?"Ei yhteyttä":(failed?"Vanha ":"Päiv. ")+TrainData.CLOCK.format(Instant.ofEpochMilli(last));
        if(board==null)updated="Ei yhteyttä";
        v.setTextViewText(R.id.updated,updated);v.setTextColor(R.id.updated,failed?ORANGE:LIGHT);
        fill(v,SOUTH,board==null?null:board.south,failed,true);fill(v,NORTH,board==null?null:board.north,failed,true);
        for(int i=0;i<HKI.length;i++)fill(v,HKI[i],hki==null?null:hki.get(TrainData.HKI_LINES[i]),failedHki,false);
        int[] ids=ids(c);if(ids.length>0)AppWidgetManager.getInstance(c).updateAppWidget(ids,v);
    }
    private static void fill(RemoteViews v,int[][] slots,List<TrainData.Departure> rows,boolean stale,boolean showLine){
        for(int i=0;i<slots.length;i++){
            int[] slot=slots[i];TrainData.Departure d=rows!=null&&rows.size()>i?rows.get(i):null;
            if(d==null){v.setTextViewText(slot[0],"—");v.setTextViewText(slot[1],i==0?(rows==null?"Ei tietoa":"Ei lähtöjä"):"");v.setTextColor(slot[1],LIGHT);continue;}
            String time=d.unknownDelay&&!d.cancelled?"– – : – –":TrainData.CLOCK.format(d.displayTime());
            v.setTextViewText(slot[0],showLine?d.line+" "+time:time);
            long delay=d.delay(); String status;int color;
            if(d.cancelled){status="Peruttu";color=RED;}
            else if(stale){status="Vanha tieto";color=ORANGE;}
            else if(d.unknownDelay){status="Myöh., ei arviota";color=ORANGE;}
            else if(!d.forecastKnown){status="Aikataulussa";color=LIGHT;}
            else if(delay>0){status="+"+delay+" min";color=ORANGE;}
            else if(delay<0){status="−"+(-delay)+" min";color=ORANGE;}
            else {status="Ajallaan";color=GREEN;}
            if(!d.track.isEmpty()&&!d.cancelled&&!stale&&!d.unknownDelay)status+=(status.isEmpty()?"":" · ")+"R"+d.track;
            v.setTextViewText(slot[1],status);v.setTextColor(slot[1],color);
        }
    }
}
