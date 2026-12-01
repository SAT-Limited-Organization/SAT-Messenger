import subprocess, sys, os

base_path = getattr(sys, '_MEIPASS', os.path.dirname(os.path.abspath(__file__)))
adb = os.path.join(base_path, 'adb.exe')
apk = os.path.join(base_path, 'SAT-Messenger.apk')

subprocess.run([adb, 'connect', '127.0.0.1:5555'])
subprocess.run([adb, 'install', '-r', apk])
subprocess.run([adb, 'shell', 'monkey', '-p', 'com.satlimited.messenger', '-c', 'android.intent.category.LAUNCHER', '1'])
