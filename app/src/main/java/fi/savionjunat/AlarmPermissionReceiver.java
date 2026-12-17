package fi.savionjunat;
import android.content.*;
public final class AlarmPermissionReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){TrainWidget.request(c);}
}
