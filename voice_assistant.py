import os
import platform
import subprocess


def speak(text):
    """Speak a message using the OS voice if available."""
    if not text:
        return

    system = platform.system().lower()
    if system == 'windows':
        try:
            import pyttsx3
            engine = pyttsx3.init()
            engine.setProperty('rate', 140)
            engine.setProperty('volume', 1.0)
            engine.say(text)
            engine.runAndWait()
            return
        except Exception as exc:
            print('pyttsx3 failed:', exc)

        try:
            import win32com.client
            speaker = win32com.client.Dispatch('SAPI.SpVoice')
            speaker.Speak(text)
            return
        except Exception as exc:
            print('win32com failed:', exc)
    elif system == 'linux':
        try:
            subprocess.run(['espeak', text], check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            return
        except Exception:
            pass
    elif system == 'darwin':
        try:
            subprocess.run(['say', text], check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            return
        except Exception:
            pass

    print(text)
