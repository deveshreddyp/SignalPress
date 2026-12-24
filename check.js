const {SmartSpectraSDK}=require('@smartspectra/node-sdk')
console.log('SmartSpectra loaded. Cameras detected:', SmartSpectraSDK.availableCameras().length)
console.log('To use camera mode, place your personal SDK key in .env and run npm start.')
