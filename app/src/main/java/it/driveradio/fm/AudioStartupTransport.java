package it.driveradio.fm;

import android.os.*;

/** Reviewed radio-session calls only: no generic commands, source IDs, band or volume writes. */
final class AudioStartupTransport {
    static void check(IBinder service) throws RemoteException {
        if (!RadioReadPolicy.DESCRIPTOR.equals(service.getInterfaceDescriptor())) throw new SecurityException("Servizio radio inatteso");
    }
    static void open(IBinder service, IBinder callback, String packageName) throws RemoteException {
        check(service);
        if (callback == null || !"it.driveradio.fm".equals(packageName)) throw new IllegalArgumentException("Identità client non valida");
        Parcel request = Parcel.obtain(), reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(RadioReadPolicy.DESCRIPTOR);
            request.writeStrongBinder(callback); request.writeString(packageName);
            if (!service.transact(1, request, reply, 0)) throw new RemoteException("open non supportato");
            reply.readException(); if (reply.dataAvail() != 0) throw new RemoteException("Risposta open inattesa");
        } finally { reply.recycle(); request.recycle(); }
    }
    static void enableAudio(IBinder service) throws RemoteException {
        check(service);
        Parcel request = Parcel.obtain(), reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(RadioReadPolicy.DESCRIPTOR);
            if (!service.transact(29, request, reply, 0)) throw new RemoteException("unMute non supportato");
            reply.readException(); if (reply.dataAvail() != 0) throw new RemoteException("Risposta unMute inattesa");
        } finally { reply.recycle(); request.recycle(); }
    }
    static void close(IBinder service) throws RemoteException {
        check(service);
        Parcel request = Parcel.obtain(), reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(RadioReadPolicy.DESCRIPTOR);
            if (!service.transact(2, request, reply, 0)) throw new RemoteException("close non supportato");
            reply.readException(); if (reply.dataAvail() != 0) throw new RemoteException("Risposta close inattesa");
        } finally { reply.recycle(); request.recycle(); }
    }
}
