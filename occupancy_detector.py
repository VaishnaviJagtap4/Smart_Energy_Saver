import cv2
use_hog = True
try:
    hog = cv2.HOGDescriptor()
    hog.setSVMDetector(cv2.HOGDescriptor_getDefaultPeopleDetector())
except Exception:
    hog = None
    use_hog = False

def detect_occupancy_from_camera(camera_index=0, show=False):
    cap = cv2.VideoCapture(camera_index)
    if not cap.isOpened():
        raise RuntimeError('Cannot open webcam')
    occupancy = False
    try:
        # If HOG is available, use it for people detection
        if use_hog:
            ret, frame = cap.read()
            if not ret:
                return False
            gray = cv2.resize(frame, (640, 480))
            boxes, weights = hog.detectMultiScale(gray, winStride=(8,8))
            if len(boxes) > 0:
                occupancy = True
            if show:
                for (x,y,w,h) in boxes:
                    cv2.rectangle(gray, (x,y), (x+w, y+h), (0,255,0), 2)
                cv2.imshow('Occupancy', gray)
                cv2.waitKey(1)
        else:
            # Fallback: simple motion detection (frame differencing)
            ret, frame1 = cap.read()
            if not ret:
                return False
            ret, frame2 = cap.read()
            if not ret:
                return False
            gray1 = cv2.cvtColor(cv2.resize(frame1, (640, 480)), cv2.COLOR_BGR2GRAY)
            gray2 = cv2.cvtColor(cv2.resize(frame2, (640, 480)), cv2.COLOR_BGR2GRAY)
            diff = cv2.absdiff(gray1, gray2)
            _, thresh = cv2.threshold(diff, 25, 255, cv2.THRESH_BINARY)
            non_zero = cv2.countNonZero(thresh)
            # If significant motion, assume occupancy
            if non_zero > 5000:
                occupancy = True
            if show:
                cv2.imshow('Motion', thresh)
                cv2.waitKey(1)
    finally:
        cap.release()
        if show:
            cv2.destroyAllWindows()
    return occupancy


def capture_frame(camera_index=0):
    cap = cv2.VideoCapture(camera_index)
    if not cap.isOpened():
        raise RuntimeError('Cannot open webcam')
    try:
        ret, frame = cap.read()
        if not ret:
            raise RuntimeError('Cannot read camera frame')
        ret, jpeg = cv2.imencode('.jpg', frame)
        if not ret:
            raise RuntimeError('Cannot encode camera frame')
        return jpeg.tobytes()
    finally:
        cap.release()

if __name__ == '__main__':
    print('Occupancy:', detect_occupancy_from_camera())
