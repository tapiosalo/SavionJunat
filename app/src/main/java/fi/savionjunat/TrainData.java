package fi.savionjunat;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class TrainData {
    static final String URL_STRING = "https://rata.digitraffic.fi/api/v1/live-trains/station/SAV?arrived_trains=0&arriving_trains=0&departed_trains=5&departing_trains=30&include_nonstopping=false&train_categories=Commuter";
    static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(ZoneId.of("Europe/Helsinki"));
    static final class Departure {
        final Instant scheduled, expected;
        final boolean cancelled, forecastKnown, unknownDelay;
        final String line, track;
        Departure(Instant s, Instant e, boolean c, boolean known, boolean unknown, String l, String t) { scheduled=s; expected=e; cancelled=c; forecastKnown=known; unknownDelay=unknown; line=l; track=t; }
        Instant displayTime() { return cancelled ? scheduled : expected; }
        long delay() { return Math.round(Duration.between(scheduled, expected).toMillis()/60000.0); }
    }
    static final class Board {
        final List<Departure> south = new ArrayList<>(), north = new ArrayList<>();
    }
    static String fetch() throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(URL_STRING).openConnection();
        c.setConnectTimeout(3000); c.setReadTimeout(4000);
        c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("Digitraffic-User","SavionJunat/1.0");
        try {
            if(c.getResponseCode()!=200) throw new IOException("HTTP "+c.getResponseCode());
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] b=new byte[8192]; int n;
                while((n=in.read(b))!=-1) {out.write(b,0,n); if(out.size()>8000000) throw new IOException("Liian suuri vastaus");}
                return out.toString(StandardCharsets.UTF_8.name());
            }
        } finally { c.disconnect(); }
    }
    static Instant instant(JSONObject o,String key) {
        String s=o.optString(key,""); if(s.isEmpty()||s.equals("null"))return null;
        try{return Instant.parse(s);}catch(Exception e){return null;}
    }
    static Board parse(String json,Instant now) throws JSONException {
        Board board=new Board(); JSONArray trains=new JSONArray(json);
        for(int i=0;i<trains.length();i++) {
            JSONObject t=trains.getJSONObject(i); String line=t.optString("commuterLineID","");
            if(line.isEmpty()) continue;
            JSONArray rows=t.optJSONArray("timeTableRows"); if(rows==null) continue;
            for(int j=0;j<rows.length();j++) {
                JSONObject row=rows.getJSONObject(j);
                if(!"SAV".equals(row.optString("stationShortCode"))||!"DEPARTURE".equals(row.optString("type")))continue;
                boolean cancelled=t.optBoolean("cancelled")||row.optBoolean("cancelled");
                if(!row.optBoolean("trainStopping")||(!row.optBoolean("commercialStop")&&!cancelled))continue;
                Instant scheduled=instant(row,"scheduledTime"), forecast=instant(row,"liveEstimateTime");
                if(scheduled==null||instant(row,"actualTime")!=null)continue;
                boolean unknown=row.optBoolean("unknownDelay");
                Instant expected=forecast==null?scheduled:forecast;
                if(!(cancelled?scheduled:expected).isAfter(now)&&!(unknown&&!cancelled&&scheduled.isAfter(now.minusSeconds(1800))))continue;
                // Determine direction from subsequent stops, even if the destination changes.
                List<Departure> target=null;
                for(int k=j+1;k<rows.length();k++) {
                    String station=rows.getJSONObject(k).optString("stationShortCode");
                    if("HKI".equals(station)) {target=board.south;break;}
                    if("KE".equals(station)) {target=board.north;break;}
                }
                if(target==null) { // fallback to actual platform at Savio
                    if("4".equals(row.optString("commercialTrack")))target=board.south;
                    else if("3".equals(row.optString("commercialTrack")))target=board.north;
                }
                if(target!=null) target.add(new Departure(scheduled,expected,cancelled,forecast!=null,unknown,line,row.optString("commercialTrack","")));
            }
        }
        Comparator<Departure> cmp=Comparator.comparing(Departure::displayTime);
        board.south.sort(cmp);board.north.sort(cmp);return board;
    }
}
