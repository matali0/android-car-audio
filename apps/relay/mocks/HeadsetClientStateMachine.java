package com.android.bluetooth.hfpclient;
import java.util.*;import android.bluetooth.*;import android.os.*;
class HfpClientCall {boolean mOutgoing=true,mMultiParty;int mState=3;BluetoothDevice mDevice;UUID mUUID=UUID.randomUUID();}
public class HeadsetClientStateMachine{
 public Map<Integer,HfpClientCall> mCalls=new HashMap<>();public BluetoothDevice mCurrentDevice=new BluetoothDevice();public boolean mAudioRouteAllowed=true,mAcceptCall;static final int DIAL_NUMBER=10;
 public class Connected { public boolean processMessage(Message m){return mCurrentDevice!=null;} void processAudioEvent(int i,BluetoothDevice d){} }
 public Message msg(){Message m=new Message();m.what=10;HfpClientCall c=new HfpClientCall();c.mDevice=mCurrentDevice;m.obj=c;mCalls.put(-1,c);return m;}
}
