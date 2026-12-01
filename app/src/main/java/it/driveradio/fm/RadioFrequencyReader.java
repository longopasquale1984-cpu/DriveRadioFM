package it.driveradio.fm;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/** Only zero-argument getters; no open, close, callbacks, tuning, or audio control. */
final class RadioFrequencyReader {
    static int[] read(IBinder service) throws RemoteException {
        if (!RadioReadPolicy.DESCRIPTOR.equals(service.getInterfaceDescriptor())) {
            throw new SecurityException("Il servizio non espone l'interfaccia IRadio attesa");
        }
        return new int[]{readFrequency(service), readBand(service)};
    }
    private static int readFrequency(IBinder service) throws RemoteException {
        Parcel request = Parcel.obtain(), reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(RadioReadPolicy.DESCRIPTOR);
            if (!service.transact(RadioReadPolicy.GET_FREQUENCY, request, reply, 0))
                throw new RemoteException("getFreq non supportato");
            reply.readException();
            if (reply.dataAvail() != 4) throw new RemoteException("Risposta getFreq inattesa");
            return reply.readInt();
        } finally { reply.recycle(); request.recycle(); }
    }
    private static int readBand(IBinder service) throws RemoteException {
        Parcel request = Parcel.obtain(), reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(RadioReadPolicy.DESCRIPTOR);
            if (!service.transact(RadioReadPolicy.GET_BAND, request, reply, 0))
                throw new RemoteException("getBand non supportato");
            reply.readException();
            if (reply.dataAvail() != 4) throw new RemoteException("Risposta getBand inattesa");
            return reply.readInt();
        } finally { reply.recycle(); request.recycle(); }
    }
}
