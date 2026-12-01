Pod::Spec.new do |s|
  s.name           = 'AlarmNative'
  s.version        = '1.0.0'
  s.summary        = 'Native alarm scheduler'
  s.description    = 'Schedules alarms natively with AlarmManager'
  s.author         = ''
  s.homepage       = 'https://docs.expo.dev/modules/'
  s.platforms      = { :ios => '15.1' }
  s.source         = { git: '' }
  s.static_framework = true
  s.dependency 'ExpoModulesCore'
  s.source_files = "**/*.{h,m,mm,swift,hpp,cpp}"
end
