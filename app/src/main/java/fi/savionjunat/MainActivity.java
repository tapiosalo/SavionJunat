package fi.savionjunat;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.graphics.Color;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private TextView status;
    @Override public void onCreate(Bundle b){super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(40,70,40,40);l.setBackgroundColor(0xFF141827);
        TextView title=new TextView(this);title.setText("Savion junat");title.setTextSize(30);title.setTextColor(Color.WHITE);l.addView(title);
        TextView info=new TextView(this);info.setText("Kaksi seuraavaa lähijunaa Saviolta Keravalle ja Helsinkiin sekä Helsingistä lähtevät K-, R- ja Z-junat. Lähtöajat, myöhästymiset ja peruutukset Fintrafficin Digitrafficista.\n\nLisää widget aloitusnäyttöön. Widgetin napautus päivittää tiedot heti.");info.setTextSize(16);info.setTextColor(0xFFE0E5F0);l.addView(info);
        Button pin=new Button(this);pin.setText("Lisää widget aloitusnäyttöön");pin.setOnClickListener(v->{AppWidgetManager m=AppWidgetManager.getInstance(this);if(m.isRequestPinAppWidgetSupported())m.requestPinAppWidget(new ComponentName(this,TrainWidget.class),null,null);else Toast.makeText(this,"Lisää widget aloitusnäytön widget-valikosta.",Toast.LENGTH_LONG).show();});l.addView(pin);
        Button permission=new Button(this);permission.setText("Salli tiheämpi automaattipäivitys");permission.setOnClickListener(v->{if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms()){try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Avaa asetuksista Hälytykset ja muistutukset.",Toast.LENGTH_LONG).show();}}else Toast.makeText(this,"Tiheämpi päivitys on sallittu.",Toast.LENGTH_SHORT).show();});l.addView(permission);
        status=new TextView(this);status.setTextSize(14);status.setTextColor(0xFFBBC3D6);l.addView(status);
        ScrollView scroll=new ScrollView(this);scroll.addView(l);setContentView(scroll);
    }
    @Override protected void onResume(){super.onResume();if(status!=null){boolean exact=Build.VERSION.SDK_INT<31||getSystemService(AlarmManager.class).canScheduleExactAlarms();status.setText(exact?"Tavoitepäivitys 2 min näytön ollessa päällä, 15 min muuten. Android voi viivästyttää päivityksiä.":"Tavoitepäivitys 15 min. Salli tiheämpi päivitys, jos haluat noin 2 min välin näytön ollessa päällä.");}TrainWidget.request(this);}
}
