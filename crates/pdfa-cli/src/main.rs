use clap::Parser;
use pdfa_cli::{commands, Cli, Commands};

fn main() {
    env_logger::init_from_env(env_logger::Env::default().default_filter_or("info"));

    let cli = Cli::parse();

    let result = match cli.command {
        Commands::Convert(args) => commands::run_convert(args),
        Commands::Info(args) => commands::run_info(args),
    };

    if let Err(error) = result {
        eprintln!("Error: {error:#}");
        std::process::exit(1);
    }
}
