package android.os;
public interface IBinder {
    String getInterfaceDescriptor() throws RemoteException;
    boolean transact(int code, Parcel request, Parcel reply, int flags) throws RemoteException;
}
