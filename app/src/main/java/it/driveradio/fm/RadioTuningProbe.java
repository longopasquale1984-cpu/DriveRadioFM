package it.driveradio.fm;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Single explicit setFreq request; never opens/closes a radio session or controls audio. */
final class RadioTuningProbe {
    static final int SET_FREQUENCY = 3;
    static int[] tune(IBinder service, int targetKhz, AtomicBoolean cancelled) throws RemoteException {
        if (targetKhz < 87500 || targetKhz > 108000 || targetKhz % 100 != 0)
            throw new IllegalArgumentException("Frequenza fuori intervallo o passo non valido");
        int[] before = RadioFrequencyReader.read(service);
        if (before[1] != 1 || before[0] < 87500 || before[0] > 108000)
            throw new IllegalStateException("Banda o unità diverse da quelle verificate: sintonia non inviata");
        if (cancelled.get()) throw new IllegalStateException("Prova annullata prima della sintonia");
        Parcel request = Parcel.obtain(), reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(RadioReadPolicy.DESCRIPTOR);
            request.writeInt(targetKhz);
            // Final cancellation check immediately before the single write transaction.
            if (cancelled.get()) throw new IllegalStateException("Prova annullata prima della sintonia");
            if (!service.transact(SET_FREQUENCY, request, reply, 0))
                throw new RemoteException("setFreq non supportato");
            reply.readException();
            if (reply.dataAvail() != 0) throw new RemoteException("Risposta setFreq inattesa; verifica la radio originale");
        } finally { reply.recycle(); request.recycle(); }
        if (cancelled.get()) throw new IllegalStateException("Richiesta già inviata, verifica la radio originale");
        return RadioFrequencyReader.read(service);
    }
}
