package com.cagri.titresim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;

        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0 || parts[0] == null) return;

        SharedPreferences sp = context.getSharedPreferences(CallReceiver.PREFS, Context.MODE_PRIVATE);
        String from = parts[0].getOriginatingAddress();

        // Önce eşten gelen acil durum mesajı mı? Bu, diğer ayarlardan bağımsız çalışır.
        StringBuilder body = new StringBuilder();
        for (SmsMessage m : parts) {
            if (m != null && m.getMessageBody() != null) body.append(m.getMessageBody());
        }
        if (Emergency.handleIncoming(context, sp, from, body.toString())) return;

        if (!sp.getBoolean(Messages.KEY_SMS, true)) return;

        // Gönderen numara listedeki bir kişiyle eşleşiyor mu? (banka gibi harfli göndericiler eşleşmez)
        Messages.fire(context, sp, CallReceiver.find(sp, from));
    }
}
