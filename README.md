<p align="center">
  <img src="docs/banner.svg" alt="SMARS Control: drive a real robot with your thumb" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/status-works%20on%20the%20real%20robot-0F7A5A?labelColor=131C3F" alt="Status: works on the real robot">
  <img src="https://img.shields.io/badge/Android-8.0%2B-1F4FE0?logo=android&logoColor=white&labelColor=131C3F" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Java-17-163AAB?labelColor=131C3F" alt="Java 17">
  <img src="https://img.shields.io/badge/ESP32--CAM-Wi--Fi-E02B3C?logo=espressif&logoColor=white&labelColor=131C3F" alt="ESP32-CAM over Wi-Fi">
</p>

<p align="center">
  <a href="https://github.com/benabboufatimazohra/smars-control/raw/main/apk/SMARS-Control.apk"><b>⬇️ Download the app (APK)</b></a>
  &nbsp;·&nbsp;
  <a href="docs/guide.pdf"><b>📘 Illustrated guide (PDF, in French)</b></a>
</p>

## 🤖 What is SMARS Control?

SMARS Control is an Android app that drives a small **SMARS robot on tracks** over Wi-Fi. You see what the robot sees, and you move it by pushing a little robot on the screen with your thumb.

It can also drive by itself: show it something **red** and it follows it.

No robot? The built-in **simulation** lets you try everything on your phone.

## 📷 The real robot

<p align="center">
  <img src="docs/robot/front.jpg" width="31%" alt="The robot from the front: ESP32-CAM and distance sensor">
  <img src="docs/robot/side.jpg" width="31%" alt="The robot from the side: white tracks and blue body">
  <img src="docs/robot/back.jpg" width="31%" alt="The robot from the back: power switch and voltage display">
</p>

The ESP32-CAM on top films and receives the orders. The power switch and the voltage display are at the back.

## 📸 The app

<p align="center">
  <img src="docs/screenshots/follow.png" width="88%" alt="The robot follows a red ball in the simulation">
</p>
<p align="center"><i>Following a red ball in the simulation. The white corners show what the robot has spotted.</i></p>

| Driving | When the robot is connected (French version) |
|:---:|:---:|
| <img src="docs/screenshots/drive.png" width="400" alt="Pushing the robot forward in the simulation"> | <img src="docs/accueil.png" width="400" alt="Home screen in French: the robot has been found"> |

## ✨ Features

| | Feature | Details |
|:---:|---|---|
| 🔍 | **Finds the robot by itself** | Searches the Wi-Fi network, with no IP address to type |
| 🎥 | **Live video** | The robot's camera fills the screen |
| 👍 | **One-thumb driving** | Up, down, left or right; let go and it stops |
| 🔴 | **Follows a red object** | Searches, drives toward it and stops when it's close |
| 🛑 | **STOP button** | Reacts as soon as it's touched |
| 🎮 | **Simulation** | A virtual room and a red ball, with no robot needed |
| 🔧 | **Simple settings** | Fix reversed motors or an upside-down camera without rewiring |
| 🌍 | **Two languages** | English and French |

## 🏗️ Architecture

```mermaid
flowchart TB
    subgraph APP["📱 Android app"]
        HOME["MainActivity<br/>finds the robot"]
        DRIVE["DriveActivity<br/>driving screen"]
        PAD["PadView<br/>push with the thumb"]
        AUTO["RedTracker + ChaseController<br/>spot red, then steer"]
        ROBOT{"Robot"}
        HTTP["HttpRobot<br/>orders + video"]
        SIM["SimRobot<br/>simulation"]
    end

    subgraph CAR["🤖 SMARS robot"]
        ESP["ESP32-CAM<br/>camera + web server"]
        MOTORS["Two motors<br/>left and right tracks"]
    end

    HOME --> DRIVE
    PAD -->|"thumb"| DRIVE
    DRIVE -->|"images"| AUTO
    AUTO -->|"autopilot"| DRIVE
    DRIVE --> ROBOT
    ROBOT --> HTTP
    ROBOT --> SIM
    HTTP -->|"orders, port 80"| ESP
    ESP -->|"video, port 81"| HTTP
    ESP --> MOTORS

    classDef screen fill:#DCE6FB,stroke:#1F4FE0,color:#131C3F
    classDef link fill:#1F4FE0,stroke:#DCE6FB,color:#FFFFFF
    classDef auto fill:#E02B3C,stroke:#DCE6FB,color:#FFFFFF
    classDef robot fill:#0F4A4C,stroke:#DCE6FB,color:#FFFFFF

    class HOME,DRIVE,PAD screen
    class ROBOT,HTTP,SIM link
    class AUTO auto
    class ESP,MOTORS robot

    style APP fill:#131C3F,stroke:#1F4FE0,color:#FFFFFF
    style CAR fill:#131C3F,stroke:#0F7A5A,color:#FFFFFF
    linkStyle default stroke:#8E9ABD,stroke-width:2px
```

⚪ screens · 🔵 connection · 🔴 autopilot · 🟢 robot

<details>
<summary><b>Code layout</b></summary>

| File | Role |
|---|---|
| `MainActivity`, `DriveActivity` | The two screens |
| `ui/PadView` | The little robot you push |
| `ui/RobotArt`, `ui/BuddyView`, `ui/CameraView` | Drawings and camera image |
| `robot/DriveMath` | Turns the thumb position into motor speeds |
| `robot/HttpRobot`, `robot/RobotApi` | Link with the ESP32-CAM |
| `robot/MjpegReader`, `FrameDecoder` | Read and decode the video |
| `robot/SimRobot` | Simulated robot |
| `robot/RedTracker`, `robot/ChaseController` | Red detection and autopilot |
| `robot/RobotScanner`, `WifiNetworks` | Search for the robot on the Wi-Fi |

</details>

## 🔴 How it follows a red object

1. **Look:** each camera image is cut into small blocks, and the app keeps the red ones.
2. **Choose:** neighbouring red blocks are grouped, and the best group becomes the target.
3. **Steer:** a PID controller turns the robot to keep the target in the centre. The closer it gets, the slower it goes.
4. **Stop:** when the target fills most of the image, the robot has caught it.

If it loses the target, it stops, then turns step by step to look for it. Touching the pad gives you back control at any time.

## 📡 How the app talks to the robot

| Request | Role |
|---|---|
| `GET /status` | Find the robot and check the connection |
| `GET /drive?cmd=FORWARD&left=200&right=200` | Motor speeds, from -255 to 255 |
| `GET /stop` | Stop the motors |
| `GET :81/stream` | Camera images (MJPEG) |

All orders share one open connection, because the board accepts only 7.

### Safety

- The app repeats each order while driving. After 600 ms of silence, the robot cuts its motors.
- Leaving the driving screen stops the robot.
- If the connection drops, the pad lets go, so the robot can't jump when the Wi-Fi comes back.
- The autopilot stops if it gets no new image for 600 ms.

## 🚀 Getting started

### Just try it

1. Download the [APK](https://github.com/benabboufatimazohra/smars-control/raw/main/apk/SMARS-Control.apk) on a phone with Android 8 or newer, and install it.
2. **Without a robot:** tap **Try without the robot**.
3. **With the robot:** switch it on, connect the phone to the same Wi-Fi, and the app finds it.

Installation, connection and troubleshooting are explained in the [illustrated guide](docs/guide.pdf).

### Build it yourself

```bash
git clone https://github.com/benabboufatimazohra/smars-control.git
```

Open the folder in Android Studio, wait for the Gradle sync, then press **Run ▶**. The tests cover driving, red detection and the autopilot:

```bash
./gradlew test
```

The robot's Arduino code is not in this repository.

## 🌱 Where it comes from

SMARS Control is the finished version of **[Car Control](https://github.com/benabboufatimazohra/CarControl)**, my first Wi-Fi remote for an ESP32 car. It adds live video, the autopilot and the automatic search for the robot.
